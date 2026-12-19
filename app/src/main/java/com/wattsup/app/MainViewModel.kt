package com.wattsup.app

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wattsup.app.data.DriveApiResult
import com.wattsup.app.data.DriveAuthOutcome
import com.wattsup.app.data.GoogleDriveRestore
import com.wattsup.app.data.ReminderScheduler
import com.wattsup.app.data.SettingsRepository
import com.wattsup.app.data.WorkoutRepository
import com.wattsup.app.widget.PushupHeatmapWidgetProvider
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.BackupCodec
import com.wattsup.app.domain.BackupException
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.GoogleDriveAction
import com.wattsup.app.domain.GoogleDriveRestorePreview
import com.wattsup.app.domain.GoogleDriveState
import com.wattsup.app.domain.RepCounter
import com.wattsup.app.domain.Screen
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.ui.components.RollingNumberSession
import com.wattsup.app.ui.components.screenRollingScope
import com.wattsup.app.domain.Workout
import com.wattsup.app.domain.WorkoutSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * App-wide state holder and coordinator. Screens are stateless composables; this ViewModel owns
 * navigation, settings, dashboard statistics, the live workout session, the on-device rep counter,
 * timers and persistence/queue hand-offs. All mutating entry points that can be reached from the
 * camera analyzer thread are synchronized.
 */
class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val workoutRepository = container.workoutRepository
    private val globalRepository = container.globalRepository
    private val reminderScheduler = container.reminderScheduler
    private val googleDrive = container.googleDrive

    private val repCounter = RepCounter()

    private val _today = MutableStateFlow(LocalDate.now())
    private val _navStack = MutableStateFlow<List<Screen>>(emptyList())
    private val _active = MutableStateFlow<ActiveWorkout?>(null)
    private val _summary = MutableStateFlow<WorkoutSummary?>(null)
    private val _backupMessage = MutableStateFlow<String?>(null)
    private val _googleDriveState = MutableStateFlow(GoogleDriveState())
    private val _googleDriveAuthIntent = MutableStateFlow<IntentSender?>(null)

    private var lastTickRealtime = 0L
    private var pendingGoogleDriveAction: GoogleDriveAction? = null
    private var pendingGoogleDriveRestore: GoogleDriveRestore? = null

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val workouts: StateFlow<List<Workout>> = workoutRepository.workouts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dashboard: StateFlow<DashboardData> = combine(
        workouts,
        _today,
        settings.map { it.weekStart }.distinctUntilChanged(),
    ) { list, today, weekStart ->
        DashboardCalculator.compute(list, today, Locale.getDefault(), weekStart)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        DashboardCalculator.compute(emptyList(), LocalDate.now(), Locale.getDefault(), WeekStart.SUNDAY),
    )

    val global: StateFlow<GlobalUiState> = globalRepository.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, GlobalUiState(ConnectionState.CONNECTING))

    val navStack: StateFlow<List<Screen>> = _navStack.asStateFlow()

    private fun setNavStack(newStack: List<Screen>) {
        val oldStack = _navStack.value
        if (oldStack == newStack) return
        val oldScreens = oldStack.toSet()
        val newScreens = newStack.toSet()
        // Popped entries end their number-cache session; fresh pushes start clean so numbers roll
        // in again. Entries that stay in the stack (for example Home under History) keep their
        // settled values across predictive-back previews.
        for (screen in oldScreens - newScreens) RollingNumberSession.clearScope(screenRollingScope(screen))
        for (screen in newScreens - oldScreens) RollingNumberSession.clearScope(screenRollingScope(screen))
        _navStack.value = newStack
    }

    private fun updateNavStack(transform: (List<Screen>) -> List<Screen>) {
        setNavStack(transform(_navStack.value))
    }
    val activeWorkout: StateFlow<ActiveWorkout?> = _active.asStateFlow()
    val summary: StateFlow<WorkoutSummary?> = _summary.asStateFlow()
    val trackingState: StateFlow<TrackingState> = repCounter.state
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()
    val googleDriveState: StateFlow<GoogleDriveState> = _googleDriveState.asStateFlow()

    /** One-shot consent IntentSender that the UI launches; cleared by [onGoogleDriveAuthIntentLaunched]. */
    val googleDriveAuthIntent: StateFlow<IntentSender?> = _googleDriveAuthIntent.asStateFlow()

    init {
        viewModelScope.launch {
            val initial = settingsRepository.settings.first()
            repCounter.setSensitivity(initial.sensitivity)
            setNavStack(listOf(if (initial.onboarded) Screen.Home else Screen.Onboarding))
        }
        viewModelScope.launch {
            // Fresh installs start tracking today. Upgrading from a pre-calendar build has no saved
            // start date yet, so anchor it at the earliest existing workout to keep old months
            // reachable instead of hiding them behind today's date.
            if (settingsRepository.settings.first().trackingSince.isBlank()) {
                val earliest = workoutRepository.workouts.first()
                    .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
                    .minOrNull()
                settingsRepository.setTrackingSince((earliest ?: LocalDate.now()).toString())
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                tickActiveWorkout()
                val today = LocalDate.now()
                if (_today.value != today) _today.value = today
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------------------------------------

    fun completeOnboarding(optIn: Boolean) {
        viewModelScope.launch {
            settingsRepository.completeOnboarding(optIn)
            globalRepository.onOptInChanged(optIn)
            setNavStack(listOf(Screen.Home))
        }
    }

    fun openHistory() {
        updateNavStack { stack -> if (stack.lastOrNull() == Screen.History) stack else stack + Screen.History }
    }

    fun openSettings() {
        updateNavStack { stack -> if (stack.lastOrNull() == Screen.Settings) stack else stack + Screen.Settings }
    }

    fun openWorkoutDetail(workoutId: String) {
        if (workouts.value.none { it.id == workoutId }) return
        updateNavStack { stack ->
            if (stack.lastOrNull() == Screen.HistoryDetail(workoutId)) stack else stack + Screen.HistoryDetail(workoutId)
        }
    }

    fun goHome() {
        _summary.value = null
        setNavStack(listOf(Screen.Home))
    }

    /**
     * Handles the system Back button / back pill. On the active workout, Back has the same
     * meaning as the X button: save if there are reps, otherwise return Home.
     */
    fun onBack() {
        val stack = _navStack.value
        val top = stack.lastOrNull() ?: return
        if (top == Screen.Workout) {
            finishWorkout()
            return
        }
        if (top == Screen.Onboarding) return
        if (stack.size > 1) {
            val next = stack.dropLast(1)
            if (top is Screen.Summary) _summary.value = null
            setNavStack(next)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------------------------------

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setSensitivity(value: Sensitivity) {
        repCounter.setSensitivity(value)
        viewModelScope.launch { settingsRepository.setSensitivity(value) }
    }

    fun setWeekStart(value: WeekStart) {
        viewModelScope.launch { settingsRepository.setWeekStart(value) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRemindersEnabled(enabled)
            if (enabled) {
                val minutes = settingsRepository.settings.first().reminderMinutes
                reminderScheduler.schedule(minutes)
            } else {
                reminderScheduler.cancel()
            }
        }
    }

    fun setReminderMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setReminderMinutes(minutes)
            val updated = settingsRepository.settings.first()
            if (updated.remindersEnabled) reminderScheduler.schedule(updated.reminderMinutes)
        }
    }

    fun setGlobalOptIn(optIn: Boolean) {
        viewModelScope.launch {
            settingsRepository.setGlobalOptIn(optIn)
            globalRepository.onOptInChanged(optIn)
        }
    }

    fun setServerUrl(url: String) {
        val normalized = url.trim().trimEnd('/')
        viewModelScope.launch {
            val current = settingsRepository.settings.first().serverUrl
            if (normalized != current) settingsRepository.setServerUrl(normalized)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            workoutRepository.clearHistory()
            // A reset starts a fresh tracking window: calendar restarts today and local
            // shared-reps stats return to zero. Already accepted global reps stay counted.
            settingsRepository.resetTrackingState(LocalDate.now().toString())
            _summary.value = null
            refreshHeatmapWidget()
        }
    }

    private fun refreshHeatmapWidget() {
        runCatching { PushupHeatmapWidgetProvider.requestRefresh(container.appContext) }
    }

    fun clearBackupMessage() {
        _backupMessage.value = null
    }

    /** Writes a JSON backup of all workouts plus the calendar start date to a SAF document. */
    fun exportData(uri: Uri) {
        viewModelScope.launch {
            _backupMessage.value = null
            val message = try {
                val settings = settingsRepository.settings.first()
                val workouts = workoutRepository.workouts.first()
                val trackingSince = parseTrackingSince(settings.trackingSince)
                val effective = BackupCodec.effectiveTrackingSince(trackingSince, workouts)
                val json = BackupCodec.encode(effective, workouts)
                withContext(Dispatchers.IO) {
                    val resolver = container.appContext.contentResolver
                    // Prefer write-truncate for existing files; some providers only accept "w".
                    val stream = try {
                        resolver.openOutputStream(uri, "wt")
                    } catch (_: Exception) {
                        resolver.openOutputStream(uri, "w")
                    } ?: throw BackupException("couldn't open the selected file")
                    stream.use { output ->
                        output.write(json.toByteArray(Charsets.UTF_8))
                        output.flush()
                    }
                }
                val noun = if (workouts.size == 1) "workout" else "workouts"
                "backup saved with ${workouts.size} $noun. history starts $effective."
            } catch (error: Exception) {
                "couldn't export data: ${error.message ?: "unknown error"}"
            }
            _backupMessage.value = message
        }
    }

    /**
     * Reads and validates a backup, replaces local history (never queued for the global counter)
     * and restores the calendar's tracking start date from the file.
     */
    fun importData(uri: Uri) {
        viewModelScope.launch {
            _backupMessage.value = null
            val message = try {
                val text = withContext(Dispatchers.IO) { readBackupText(uri) }
                val payload = BackupCodec.decode(text)
                val effective = BackupCodec.effectiveTrackingSince(payload.trackingSince, payload.workouts)
                workoutRepository.replaceAll(payload.workouts)
                settingsRepository.setTrackingSince(effective.toString())
                _summary.value = null
                refreshHeatmapWidget()
                val noun = if (payload.workouts.size == 1) "workout" else "workouts"
                "imported ${payload.workouts.size} $noun. history was replaced and history starts $effective."
            } catch (error: Exception) {
                "couldn't import this file: ${error.message ?: "unknown error"}"
            }
            _backupMessage.value = message
        }
    }

    private fun readBackupText(uri: Uri): String {
        val resolver = container.appContext.contentResolver
        val input = resolver.openInputStream(uri) ?: throw BackupException("couldn't open the selected file")
        input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BACKUP_BYTES) {
                    throw BackupException("file is too large to be a watts up backup")
                }
                output.write(buffer, 0, read)
            }
            return output.toString("UTF-8")
        }
    }

    private fun parseTrackingSince(raw: String): LocalDate =
        runCatching { LocalDate.parse(raw) }.getOrNull() ?: LocalDate.now()

    /**
     * On-device Google authorization, then an optional backup of all workouts plus the calendar
     * start date to the user's Drive. Nothing is uploaded unless the user explicitly taps the row.
     */
    fun backupToGoogleDrive() {
        beginGoogleDriveAction(GoogleDriveAction.BACKUP)
    }

    /** Authorizes, downloads and validates the Drive backup, then shows a replace confirmation. */
    fun restoreFromGoogleDrive() {
        beginGoogleDriveAction(GoogleDriveAction.RESTORE)
    }

    private fun beginGoogleDriveAction(action: GoogleDriveAction) {
        if (_googleDriveState.value.busy != null || _googleDriveState.value.restorePreview != null) return
        _backupMessage.value = null
        pendingGoogleDriveAction = action
        _googleDriveState.update { it.copy(busy = action) }
        viewModelScope.launch {
            when (val outcome = googleDrive.authorize()) {
                is DriveAuthOutcome.Authorized -> performGoogleDriveAction(action, outcome.accessToken)
                is DriveAuthOutcome.ResolutionRequired -> {
                    _googleDriveAuthIntent.value = outcome.intentSender
                }
                DriveAuthOutcome.Cancelled -> finishGoogleDriveAction(null)
                is DriveAuthOutcome.Failed -> finishGoogleDriveAction(outcome.message)
            }
        }
    }

    /** Called by the UI right after it launches [googleDriveAuthIntent]. */
    fun onGoogleDriveAuthIntentLaunched() {
        _googleDriveAuthIntent.value = null
    }

    /** Called if the consent IntentSender could not be launched by the activity. */
    fun onGoogleDriveAuthLaunchFailed() {
        _googleDriveAuthIntent.value = null
        finishGoogleDriveAction("couldn't open google sign-in. try again.")
    }

    /** Receives the result of the Google consent / account chooser activity. */
    fun onGoogleDriveAuthResult(resultCode: Int, data: Intent?) {
        val action = pendingGoogleDriveAction ?: return
        _googleDriveAuthIntent.value = null
        if (resultCode != Activity.RESULT_OK) {
            finishGoogleDriveAction(null)
            return
        }
        viewModelScope.launch {
            when (val outcome = googleDrive.parseAuthorizationResult(data)) {
                is DriveAuthOutcome.Authorized -> performGoogleDriveAction(action, outcome.accessToken)
                is DriveAuthOutcome.ResolutionRequired -> {
                    _googleDriveAuthIntent.value = outcome.intentSender
                }
                DriveAuthOutcome.Cancelled -> finishGoogleDriveAction(null)
                is DriveAuthOutcome.Failed -> finishGoogleDriveAction(outcome.message)
            }
        }
    }

    private suspend fun performGoogleDriveAction(action: GoogleDriveAction, accessToken: String) {
        when (action) {
            GoogleDriveAction.BACKUP -> {
                val message = try {
                    val settings = settingsRepository.settings.first()
                    val workouts = workoutRepository.workouts.first()
                    val trackingSince = parseTrackingSince(settings.trackingSince)
                    val effective = BackupCodec.effectiveTrackingSince(trackingSince, workouts)
                    val json = BackupCodec.encode(effective, workouts)
                    when (val result = withContext(Dispatchers.IO) { googleDrive.saveBackup(accessToken, json) }) {
                        is DriveApiResult.Success -> {
                            val noun = if (workouts.size == 1) "workout" else "workouts"
                            "google drive backup saved with ${workouts.size} $noun. history starts $effective."
                        }
                        is DriveApiResult.AuthExpired -> result.message
                        is DriveApiResult.Failure -> result.message
                    }
                } catch (error: Exception) {
                    "couldn't back up to google drive: ${error.message ?: "unknown error"}"
                }
                finishGoogleDriveAction(message)
            }

            GoogleDriveAction.RESTORE -> {
                val result = try {
                    withContext(Dispatchers.IO) { googleDrive.loadBackup(accessToken) }
                } catch (error: Exception) {
                    DriveApiResult.Failure("couldn't restore from google drive: ${error.message ?: "unknown error"}")
                }
                when (result) {
                    is DriveApiResult.Success -> {
                        val restore = result.value
                        pendingGoogleDriveRestore = restore
                        pendingGoogleDriveAction = null
                        _googleDriveState.value = GoogleDriveState(
                            busy = null,
                            restorePreview = GoogleDriveRestorePreview(
                                modifiedAtMs = restore.file.modifiedAtMs,
                                workoutCount = restore.workouts.size,
                                totalReps = restore.totalReps,
                                trackingSince = restore.effectiveTrackingSince,
                            ),
                        )
                    }
                    is DriveApiResult.AuthExpired -> finishGoogleDriveAction(result.message)
                    is DriveApiResult.Failure -> finishGoogleDriveAction(result.message)
                }
            }
        }
    }

    private fun finishGoogleDriveAction(message: String?) {
        pendingGoogleDriveAction = null
        _googleDriveState.update { it.copy(busy = null) }
        if (message != null) _backupMessage.value = message
    }

    /** Replaces local history with the already validated backup downloaded from Google Drive. */
    fun confirmGoogleDriveRestore() {
        val restore = pendingGoogleDriveRestore
        pendingGoogleDriveRestore = null
        if (restore == null) {
            _googleDriveState.update { it.copy(restorePreview = null) }
            return
        }
        _googleDriveState.update { it.copy(restorePreview = null, busy = GoogleDriveAction.RESTORE) }
        viewModelScope.launch {
            val message = try {
                val payload = restore.payload
                val effective = restore.effectiveTrackingSince
                workoutRepository.replaceAll(payload.workouts)
                settingsRepository.setTrackingSince(effective.toString())
                _summary.value = null
                refreshHeatmapWidget()
                val noun = if (payload.workouts.size == 1) "workout" else "workouts"
                "restored ${payload.workouts.size} $noun from google drive. history was replaced and history starts $effective."
            } catch (error: Exception) {
                "couldn't restore from google drive: ${error.message ?: "unknown error"}"
            } finally {
                _googleDriveState.update { it.copy(busy = null) }
            }
            _backupMessage.value = message
        }
    }

    fun cancelGoogleDriveRestore() {
        pendingGoogleDriveRestore = null
        _googleDriveState.update { it.copy(restorePreview = null) }
    }

    fun deleteWorkout(workoutId: String) {
        viewModelScope.launch {
            workoutRepository.deleteWorkout(workoutId)
            refreshHeatmapWidget()
            val top = _navStack.value.lastOrNull()
            if (top is Screen.HistoryDetail && top.workoutId == workoutId) {
                updateNavStack { it.dropLast(1) }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Active workout
    // ---------------------------------------------------------------------------------------------

    @Synchronized
    fun startWorkout() {
        if (_active.value != null) return
        repCounter.setSensitivity(settings.value.sensitivity)
        repCounter.reset()
        lastTickRealtime = SystemClock.elapsedRealtime()
        _summary.value = null
        _active.value = ActiveWorkout(
            id = UUID.randomUUID().toString(),
            startedAt = System.currentTimeMillis(),
            preparing = true,
            prepareRemainingMs = PREPARE_DURATION_MS,
        )
        updateNavStack { stack ->
            if (stack.lastOrNull() == Screen.Workout) stack else stack + Screen.Workout
        }
    }

    @Synchronized
    fun togglePause() {
        val session = _active.value ?: return
        if (session.resting || session.preparing) return
        if (session.paused) {
            _active.value = session.copy(paused = false)
            lastTickRealtime = SystemClock.elapsedRealtime()
            repCounter.reset()
        } else {
            _active.value = session.copy(paused = true)
            repCounter.reset()
        }
    }

    /** Ends the get-ready countdown immediately and begins tracking/calibration. */
    @Synchronized
    fun skipPrepare() {
        val session = _active.value ?: return
        if (!session.preparing) return
        _active.value = session.copy(preparing = false, prepareRemainingMs = 0L)
        lastTickRealtime = SystemClock.elapsedRealtime()
        repCounter.reset()
    }

    /** Camera preview/pipeline availability changed (permission, toggle, binding failure). */
    @Synchronized
    fun setCameraEnabled(enabled: Boolean) {
        if (!enabled) {
            repCounter.disable()
            return
        }
        val session = _active.value
        if (session != null && !session.paused && !session.resting && !session.preparing) {
            repCounter.reset()
        }
    }

    /** Called from the camera analyzer (ML Kit success/failure listener on the main thread). */
    @Synchronized
    fun onFaceSample(faceFound: Boolean, scale: Float, timestampMs: Long) {
        val session = _active.value ?: return
        if (session.paused || session.resting || session.preparing) return
        val counted = repCounter.onSample(faceFound, scale, timestampMs)
        if (counted > 0) incrementRepsLocked(counted)
    }

    /** Manual "+1". Allowed while paused; ignored during rest or when no workout is active. */
    @Synchronized
    fun addManualRep() {
        incrementRepsLocked(1)
    }

    @Synchronized
    private fun incrementRepsLocked(count: Int) {
        val session = _active.value ?: return
        if (session.resting || session.preparing || count <= 0) return
        _active.value = session.copy(
            currentReps = session.currentReps + count,
            repPulse = session.repPulse + 1,
        )
    }

    @Synchronized
    fun finishSet() {
        val session = _active.value ?: return
        if (session.resting || session.paused || session.preparing || session.currentReps <= 0) return
        _active.value = session.copy(
            completedSets = session.completedSets + session.currentReps,
            currentReps = 0,
            setNumber = session.setNumber + 1,
            resting = true,
            restRemainingMs = REST_DURATION_MS,
        )
        repCounter.reset()
    }

    @Synchronized
    fun addRestTime() {
        val session = _active.value ?: return
        if (!session.resting) return
        _active.value = session.copy(restRemainingMs = session.restRemainingMs + REST_DURATION_MS)
    }

    @Synchronized
    fun skipRest() {
        val session = _active.value ?: return
        if (!session.resting) return
        beginNextSetLocked(session, session.restMs)
    }

    @Synchronized
    private fun beginNextSetLocked(session: ActiveWorkout, restMs: Long) {
        _active.value = session.copy(
            resting = false,
            restRemainingMs = 0L,
            restMs = restMs,
            currentReps = 0,
            paused = false,
        )
        lastTickRealtime = SystemClock.elapsedRealtime()
        repCounter.reset()
    }

    @Synchronized
    private fun tickActiveWorkout() {
        val session = _active.value ?: return
        val now = SystemClock.elapsedRealtime()
        if (lastTickRealtime == 0L) {
            lastTickRealtime = now
            return
        }
        val delta = (now - lastTickRealtime).coerceIn(0L, MAX_TICK_DELTA_MS)
        lastTickRealtime = now
        if (session.preparing) {
            val remaining = (session.prepareRemainingMs - delta).coerceAtLeast(0L)
            if (remaining == 0L) {
                _active.value = session.copy(preparing = false, prepareRemainingMs = 0L)
                repCounter.reset()
            } else {
                _active.value = session.copy(prepareRemainingMs = remaining)
            }
            return
        }
        if (session.paused) return
        if (session.resting) {
            val restMs = session.restMs + delta
            val remaining = (session.restRemainingMs - delta).coerceAtLeast(0L)
            if (remaining == 0L) {
                beginNextSetLocked(session, restMs)
            } else {
                _active.value = session.copy(restRemainingMs = remaining, restMs = restMs)
            }
        } else {
            _active.value = session.copy(elapsedMs = session.elapsedMs + delta)
        }
    }

    /**
     * Ends the workout. Includes the current set when it has reps, saves to Room, queues an
     * opt-in contribution and opens Summary. With zero reps nothing is saved and Home opens.
     */
    @Synchronized
    fun finishWorkout() {
        val session = _active.value ?: return
        val sets = session.completedSets.toMutableList().apply {
            if (session.currentReps > 0) add(session.currentReps)
        }
        val totalReps = sets.sum()
        _active.value = null
        repCounter.disable()
        _summary.value = null

        if (totalReps <= 0) {
            setNavStack(listOf(Screen.Home))
            return
        }

        val completedAt = System.currentTimeMillis()
        val localDate = Instant.ofEpochMilli(completedAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        val workout = Workout(
            id = session.id,
            startedAt = session.startedAt,
            completedAt = completedAt,
            localDate = localDate,
            reps = totalReps,
            sets = sets,
            durationMs = session.elapsedMs,
            restMs = session.restMs,
        )
        val personalBest = DashboardCalculator.isPersonalBest(workout, workouts.value)
        _summary.value = WorkoutSummary(workout = workout, isPersonalBest = personalBest)
        setNavStack(listOf(Screen.Home, Screen.Summary(workout.id)))

        viewModelScope.launch {
            val optIn = settings.value.globalOptIn
            workoutRepository.saveWorkout(workout, queueContribution = optIn)
            refreshHeatmapWidget()
            if (optIn) globalRepository.requestDrain()
        }
    }

    companion object {
        private const val TICK_MS = 200L
        private const val MAX_TICK_DELTA_MS = 1_000L
        private const val REST_DURATION_MS = 30_000L
        private const val PREPARE_DURATION_MS = 3_000L
        private const val MAX_BACKUP_BYTES = 8_000_000
    }
}

class MainViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(container) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
