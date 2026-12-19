package com.wattsup.app

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wattsup.app.data.ReminderScheduler
import com.wattsup.app.data.SettingsRepository
import com.wattsup.app.data.WorkoutRepository
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.RepCounter
import com.wattsup.app.domain.Screen
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.domain.Workout
import com.wattsup.app.domain.WorkoutSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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

    private val repCounter = RepCounter()

    private val _today = MutableStateFlow(LocalDate.now())
    private val _navStack = MutableStateFlow<List<Screen>>(emptyList())
    private val _active = MutableStateFlow<ActiveWorkout?>(null)
    private val _summary = MutableStateFlow<WorkoutSummary?>(null)

    private var lastTickRealtime = 0L

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val workouts: StateFlow<List<Workout>> = workoutRepository.workouts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dashboard: StateFlow<DashboardData> = combine(workouts, _today) { list, today ->
        DashboardCalculator.compute(list, today, Locale.getDefault())
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        DashboardCalculator.compute(emptyList(), LocalDate.now(), Locale.getDefault()),
    )

    val global: StateFlow<GlobalUiState> = globalRepository.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, GlobalUiState(ConnectionState.CONNECTING))

    val navStack: StateFlow<List<Screen>> = _navStack.asStateFlow()
    val activeWorkout: StateFlow<ActiveWorkout?> = _active.asStateFlow()
    val summary: StateFlow<WorkoutSummary?> = _summary.asStateFlow()
    val trackingState: StateFlow<TrackingState> = repCounter.state

    init {
        viewModelScope.launch {
            val initial = settingsRepository.settings.first()
            repCounter.setSensitivity(initial.sensitivity)
            _navStack.value = listOf(if (initial.onboarded) Screen.Home else Screen.Onboarding)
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
            _navStack.value = listOf(Screen.Home)
        }
    }

    fun openHistory() {
        _navStack.update { stack -> if (stack.lastOrNull() == Screen.History) stack else stack + Screen.History }
    }

    fun openSettings() {
        _navStack.update { stack -> if (stack.lastOrNull() == Screen.Settings) stack else stack + Screen.Settings }
    }

    fun openWorkoutDetail(workoutId: String) {
        if (workouts.value.none { it.id == workoutId }) return
        _navStack.update { stack ->
            if (stack.lastOrNull() == Screen.HistoryDetail(workoutId)) stack else stack + Screen.HistoryDetail(workoutId)
        }
    }

    fun goHome() {
        _summary.value = null
        _navStack.value = listOf(Screen.Home)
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
            _navStack.value = next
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
            _summary.value = null
        }
    }

    fun deleteWorkout(workoutId: String) {
        viewModelScope.launch {
            workoutRepository.deleteWorkout(workoutId)
            val top = _navStack.value.lastOrNull()
            if (top is Screen.HistoryDetail && top.workoutId == workoutId) {
                _navStack.update { it.dropLast(1) }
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
        )
        _navStack.update { stack ->
            if (stack.lastOrNull() == Screen.Workout) stack else stack + Screen.Workout
        }
    }

    @Synchronized
    fun togglePause() {
        val session = _active.value ?: return
        if (session.resting) return
        if (session.paused) {
            _active.value = session.copy(paused = false)
            lastTickRealtime = SystemClock.elapsedRealtime()
            repCounter.reset()
        } else {
            _active.value = session.copy(paused = true)
            repCounter.reset()
        }
    }

    /** Camera preview/pipeline availability changed (permission, toggle, binding failure). */
    @Synchronized
    fun setCameraEnabled(enabled: Boolean) {
        if (!enabled) {
            repCounter.disable()
            return
        }
        val session = _active.value
        if (session != null && !session.paused && !session.resting) {
            repCounter.reset()
        }
    }

    /** Called from the camera analyzer (ML Kit success/failure listener on the main thread). */
    @Synchronized
    fun onFaceSample(faceFound: Boolean, scale: Float, timestampMs: Long) {
        val session = _active.value ?: return
        if (session.paused || session.resting) return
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
        if (session.resting || count <= 0) return
        _active.value = session.copy(
            currentReps = session.currentReps + count,
            repPulse = session.repPulse + 1,
        )
    }

    @Synchronized
    fun finishSet() {
        val session = _active.value ?: return
        if (session.resting || session.paused || session.currentReps <= 0) return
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
            _navStack.value = listOf(Screen.Home)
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
        _navStack.value = listOf(Screen.Home, Screen.Summary(workout.id))

        viewModelScope.launch {
            val optIn = settings.value.globalOptIn
            workoutRepository.saveWorkout(workout, queueContribution = optIn)
            if (optIn) globalRepository.requestDrain()
        }
    }

    companion object {
        private const val TICK_MS = 200L
        private const val MAX_TICK_DELTA_MS = 1_000L
        private const val REST_DURATION_MS = 30_000L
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
