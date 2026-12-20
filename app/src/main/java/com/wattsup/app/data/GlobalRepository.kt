package com.wattsup.app.data

import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.GlobalSnapshot
import com.wattsup.app.domain.GlobalUiState
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

/**
 * Owns the live global counter connection and the opt-in delivery queue.
 *
 *  - Streams `GET /api/v1/stream` over SSE with exponential backoff (1 → 2 → 4 → … → 15 s) and
 *    automatic reconnection after failures. The read timeout is larger than the server heartbeat,
 *    so a silent dead connection surfaces as a failure instead of hanging forever.
 *  - Exposes [state] with the latest snapshot, connection status and local receipt time. The last
 *    snapshot is cached in DataStore so Home can show an honest offline value.
 *  - Drains `pending_contributions` in the background: on start, when opt-in is enabled, when a
 *    stream snapshot arrives, after each new workout, and every 30 s while rows remain.
 *  - Turning opt-in off clears the queue. Nothing is ever posted while opt-in is false.
 *
 * All public state is immutable; network calls run on IO dispatchers and never block the UI.
 */
class GlobalRepository(
    private val settingsRepository: SettingsRepository,
    private val workoutRepository: WorkoutRepository,
    private val api: GlobalApi,
    private val scope: CoroutineScope,
) {
    private val sseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            // Server sends a heartbeat every 20 s by default; 45 s detects silent dead streams.
            .readTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val _state = MutableStateFlow(GlobalUiState(connection = ConnectionState.CONNECTING))
    val state: StateFlow<GlobalUiState> = _state.asStateFlow()
    private val _cacheLoaded = MutableStateFlow(false)
    val cacheLoaded: StateFlow<Boolean> = _cacheLoaded.asStateFlow()

    private val drainMutex = Mutex()

    init {
        scope.launch { initCacheAndStream() }
        scope.launch {
            settingsRepository.settings
                .map { it.globalOptIn }
                .distinctUntilChanged()
                .collectLatest { optIn ->
                    if (!optIn) {
                        drainMutex.withLock { workoutRepository.clearPendingContributions() }
                    } else {
                        drainPending()
                    }
                }
        }
        scope.launch {
            while (isActive) {
                delay(PENDING_SWEEP_INTERVAL_MS)
                if (workoutRepository.pendingCount() > 0) drainPending()
            }
        }
    }

    /**
     * Called by the ViewModel when the opt-in choice changes. Turning it off waits for any
     * in-flight request and then clears everything still queued; turning it on starts a drain.
     */
    fun onOptInChanged(optIn: Boolean) {
        scope.launch {
            if (!optIn) {
                drainMutex.withLock { workoutRepository.clearPendingContributions() }
            } else {
                drainPending()
            }
        }
    }

    /** Trigger an immediate queue drain, e.g. right after a workout finished while opted in. */
    fun requestDrain() {
        scope.launch { drainPending() }
    }

    private suspend fun initCacheAndStream() {
        val initial = settingsRepository.settings.first()
        val cachedTotal = initial.cachedGlobalTotal
        if (cachedTotal != null) {
            val cached = GlobalSnapshot(
                total = cachedTotal,
                today = initial.cachedGlobalToday ?: 0L,
                workoutsToday = initial.cachedGlobalWorkoutsToday ?: 0L,
                updatedAt = initial.cachedGlobalAt ?: 0L,
            )
            _state.value = GlobalUiState(
                connection = ConnectionState.CONNECTING,
                snapshot = cached,
                lastUpdatedAt = initial.cachedGlobalAt,
            )
        }
        _cacheLoaded.value = true

        var firstUrl = true
        settingsRepository.settings
            .map { it.serverUrl }
            .distinctUntilChanged()
            .collectLatest { url ->
                if (!firstUrl) {
                    // A new server means the old count is meaningless: drop it immediately.
                    _state.value = GlobalUiState(connection = ConnectionState.CONNECTING)
                }
                firstUrl = false
                if (url.isNotBlank()) {
                    streamLoop(url)
                }
            }
    }

    private suspend fun streamLoop(baseUrl: String) {
        var backoffMs = INITIAL_BACKOFF_MS
        while (currentCoroutineContext().isActive) {
            _state.update { current -> current.copy(connection = ConnectionState.CONNECTING) }
            val receivedSnapshot = try {
                connectOnce(baseUrl)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            _state.update { current -> current.copy(connection = ConnectionState.OFFLINE) }
            if (receivedSnapshot) backoffMs = INITIAL_BACKOFF_MS
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
        }
    }

    /** Opens one SSE connection and suspends until it fails or closes. Returns true if a snapshot arrived. */
    private suspend fun connectOnce(baseUrl: String): Boolean = suspendCancellableCoroutine { cont ->
        var receivedSnapshot = false
        val request = try {
            Request.Builder()
                .url("${baseUrl.trim().trimEnd('/')}/api/v1/stream")
                .header("Accept", "text/event-stream")
                .build()
        } catch (_: IllegalArgumentException) {
            if (cont.isActive) cont.resume(false)
            return@suspendCancellableCoroutine
        }

        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (type != null && type != "snapshot") return
                val snapshot = GlobalJson.parseSnapshotText(data) ?: return
                receivedSnapshot = true
                handleStreamSnapshot(snapshot)
            }

            override fun onClosed(eventSource: EventSource) {
                if (cont.isActive) cont.resume(receivedSnapshot)
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                if (cont.isActive) cont.resume(receivedSnapshot)
            }
        }

        val source = EventSources.createFactory(sseClient).newEventSource(request, listener)
        cont.invokeOnCancellation { source.cancel() }
    }

    private fun handleStreamSnapshot(snapshot: GlobalSnapshot) {
        val now = System.currentTimeMillis()
        val shouldPersist = updateFromSnapshot(snapshot, now)
        scope.launch {
            if (shouldPersist) settingsRepository.updateGlobalCache(snapshot, now)
            drainPending()
        }
    }

    /**
     * Thread-safe snapshot application. Ignores stale/fewer-total snapshots from out-of-order
     * callbacks, marks the connection LIVE and returns true when the cached values changed.
     */
    @Synchronized
    private fun updateFromSnapshot(snapshot: GlobalSnapshot, nowMs: Long): Boolean {
        var shouldPersist = false
        _state.update { current ->
            val existing = current.snapshot
            val stale = existing != null && (
                snapshot.total < existing.total ||
                    (snapshot.total == existing.total && snapshot.updatedAt < existing.updatedAt)
                )
            if (stale) {
                current.copy(
                    connection = ConnectionState.LIVE,
                    lastUpdatedAt = current.lastUpdatedAt ?: nowMs,
                )
            } else {
                shouldPersist = existing == null ||
                    existing.total != snapshot.total ||
                    existing.today != snapshot.today ||
                    existing.workoutsToday != snapshot.workoutsToday
                current.copy(
                    connection = ConnectionState.LIVE,
                    snapshot = snapshot,
                    lastUpdatedAt = nowMs,
                )
            }
        }
        return shouldPersist
    }

    /** Drains queued contributions sequentially. Safe to call concurrently; serialized by a Mutex. */
    private suspend fun drainPending() {
        drainMutex.withLock {
            val settings = settingsRepository.settings.first { it.deviceId.isNotBlank() }
            if (!settings.globalOptIn || settings.serverUrl.isBlank()) return
            val pending = workoutRepository.pendingContributions()
            if (pending.isEmpty()) return

            for (item in pending) {
                val latest = settingsRepository.settings.first()
                if (!latest.globalOptIn) {
                    workoutRepository.clearPendingContributions()
                    return
                }
                val result = withContext(Dispatchers.IO) {
                    api.postContribution(
                        baseUrl = latest.serverUrl,
                        deviceId = latest.deviceId,
                        workoutId = item.workoutId,
                        reps = item.reps,
                        completedAtMs = item.completedAt,
                    )
                }
                when (result) {
                    is PostResult.Accepted -> {
                        workoutRepository.removePendingContribution(item.workoutId)
                        val localDate = Instant.ofEpochMilli(item.completedAt)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .toString()
                        settingsRepository.recordSharedContribution(item.reps, localDate)
                        val now = System.currentTimeMillis()
                        val shouldPersist = updateFromSnapshot(result.snapshot, now)
                        if (shouldPersist) settingsRepository.updateGlobalCache(result.snapshot, now)
                    }

                    is PostResult.Invalid -> {
                        // Permanently rejected payload: drop it rather than retrying forever.
                        workoutRepository.removePendingContribution(item.workoutId)
                    }

                    is PostResult.Retry -> return
                }
            }
        }
    }

    companion object {
        private const val INITIAL_BACKOFF_MS = 1_000L
        private const val MAX_BACKOFF_MS = 15_000L
        private const val PENDING_SWEEP_INTERVAL_MS = 30_000L
    }
}
