package com.wattsup.app

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wattsup.app.data.CameraPerformanceProbe
import com.wattsup.app.data.DriveApiResult
import com.wattsup.app.data.DriveAuthOutcome
import com.wattsup.app.data.GoogleDriveRestore
import com.wattsup.app.data.ProfilePhotoStore
import com.wattsup.app.data.ReminderScheduler
import com.wattsup.app.data.SettingsRepository
import com.wattsup.app.data.TelemetryStore
import com.wattsup.app.data.WorkoutRepository
import com.wattsup.app.widget.PushupHeatmapWidgetProvider
import com.wattsup.app.domain.AchievementCalculator
import com.wattsup.app.domain.AchievementCelebration
import com.wattsup.app.domain.AchievementSummary
import com.wattsup.app.domain.AchievementUnlock
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.BackupCodec
import com.wattsup.app.domain.BackupException
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.DetectorTelemetryRecorder
import com.wattsup.app.domain.FaceFrameInfo
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.GoogleDriveAction
import com.wattsup.app.domain.GoogleDriveRestorePreview
import com.wattsup.app.domain.GoogleDriveState
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.domain.ProfileTab
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.domain.RepCounter
import com.wattsup.app.domain.Screen
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.StreakCalculator
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.TelemetrySessionMeta
import com.wattsup.app.domain.TelemetryUiState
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
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Profile-tab inputs derived lazily off the main thread only while the profile is visible. */
data class AchievementUiState(
    val summary: AchievementSummary,
    val heatmap: PushupHeatmap,
    val loaded: Boolean = false,
)

/** Identifies one fresh push onto the profile stack entry so its UI state can persist across detail. */
data class ProfileLaunch(
    val id: Int = 0,
    val tab: ProfileTab = ProfileTab.ACHIEVEMENTS,
)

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
    private val streakFreezeRepository = container.streakFreezeRepository

    private val repCounter = RepCounter()
    private val telemetryRecorder = DetectorTelemetryRecorder()
    private var lastFaceFrame: FaceFrameInfo? = null

    private val _today = MutableStateFlow(LocalDate.now())
    private val _navStack = MutableStateFlow<List<Screen>>(emptyList())
    private val _active = MutableStateFlow<ActiveWorkout?>(null)
    private val _summary = MutableStateFlow<WorkoutSummary?>(null)
    private val _backupMessage = MutableStateFlow<String?>(null)
    private val _googleDriveState = MutableStateFlow(GoogleDriveState())
    private val _googleDriveAuthIntent = MutableStateFlow<IntentSender?>(null)
    private val _telemetryState = MutableStateFlow(TelemetryUiState())
    private val _telemetryMessage = MutableStateFlow<String?>(null)
    private val _reviewOverlayEnabled = MutableStateFlow(false)
    private val _telemetryRecordEnabled = MutableStateFlow(false)
    private val _recordingSampleCount = MutableStateFlow(0)
    private val _celebrations = MutableStateFlow<List<AchievementCelebration>>(emptyList())
    private val _profileLaunch = MutableStateFlow(ProfileLaunch())

    private var lastTickRealtime = 0L
    private var pendingGoogleDriveAction: GoogleDriveAction? = null
    private var pendingGoogleDriveRestore: GoogleDriveRestore? = null
    private var seenAchievementKeys: MutableSet<String> = mutableSetOf()
    private val reviewMutex = Mutex()
    private val launchAtMs = System.currentTimeMillis()
    private val seedJob: Job

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val workouts: StateFlow<List<Workout>> = workoutRepository.workouts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val freezes: StateFlow<List<StreakFreeze>> = streakFreezeRepository.freezes
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dashboard: StateFlow<DashboardData> = combine(
        workouts,
        _today,
        settings.map { it.weekStart }.distinctUntilChanged(),
        freezes,
    ) { list, today, weekStart, freezeList ->
        DashboardCalculator.compute(
            workouts = list,
            today = today,
            locale = Locale.getDefault(),
            weekStart = weekStart,
            frozenDates = StreakCalculator.frozenDates(freezeList),
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        DashboardCalculator.compute(emptyList(), LocalDate.now(), Locale.getDefault(), WeekStart.SUNDAY),
    )

    val global: StateFlow<GlobalUiState> = globalRepository.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, GlobalUiState(ConnectionState.CONNECTING))

    /** Home only needs the cheap base heatmap; full achievement math waits until profile opens. */
    val homeHeatmap: StateFlow<PushupHeatmap> = combine(
        workouts,
        freezes,
        _today,
        settings.map { HeatmapSettingsInput(it.trackingSince, it.weekStart) }.distinctUntilChanged(),
    ) { list, freezeList, today, input ->
        val trackingSince = input.trackingSince.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        HeatmapCalculator.compute(
            workouts = list,
            today = today,
            weeks = HeatmapCalculator.DEFAULT_WEEKS,
            weekStart = input.weekStart,
            trackingSince = trackingSince,
            scrollableHistory = true,
            frozenDates = StreakCalculator.frozenDates(freezeList),
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyHeatmap(),
    )

    val achievementUi: StateFlow<AchievementUiState> = combine(
        workouts,
        freezes,
        _today,
        settings.map { AchievementSettingsInput(it.trackingSince, it.weekStart, it.sharedWorkoutDates) }
            .distinctUntilChanged(),
    ) { list, freezeList, today, input ->
        val trackingSince = input.trackingSince.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val summary = AchievementCalculator.compute(
            workouts = list,
            freezes = freezeList,
            trackingSince = trackingSince,
            today = today,
            weekStart = input.weekStart,
            sharedWorkoutDates = input.sharedWorkoutDates,
        )
        val heatmap = HeatmapCalculator.compute(
            workouts = list,
            today = today,
            weeks = HeatmapCalculator.DEFAULT_WEEKS,
            weekStart = input.weekStart,
            trackingSince = trackingSince,
            scrollableHistory = true,
            frozenDates = StreakCalculator.frozenDates(freezeList),
            extraBadges = summary.heatmapBadges(),
        )
        AchievementUiState(summary = summary, heatmap = heatmap, loaded = true)
    }.flowOn(Dispatchers.Default)
        // Warm the cache just after the first launch frame so opening Profile is instant.
        .onStart { delay(250L) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            AchievementUiState(
                summary = AchievementCalculator.compute(emptyList(), today = LocalDate.now()),
                heatmap = emptyHeatmap(),
                loaded = false,
            ),
        )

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
    val telemetryState: StateFlow<TelemetryUiState> = _telemetryState.asStateFlow()
    val telemetryMessage: StateFlow<String?> = _telemetryMessage.asStateFlow()
    val reviewOverlayEnabled: StateFlow<Boolean> = _reviewOverlayEnabled.asStateFlow()
    val telemetryRecordEnabled: StateFlow<Boolean> = _telemetryRecordEnabled.asStateFlow()
    val recordingSampleCount: StateFlow<Int> = _recordingSampleCount.asStateFlow()
    val celebrations: StateFlow<List<AchievementCelebration>> = _celebrations.asStateFlow()
    val profileLaunch: StateFlow<ProfileLaunch> = _profileLaunch.asStateFlow()

    /** One-shot consent IntentSender that the UI launches; cleared by [onGoogleDriveAuthIntentLaunched]. */
    val googleDriveAuthIntent: StateFlow<IntentSender?> = _googleDriveAuthIntent.asStateFlow()

    init {
        // Startup only reads settings and shows the first screen. Profile name generation,
        // history seeding, achievement math and calendar anchoring all stay off the UI thread.
        viewModelScope.launch {
            val initial = settingsRepository.settings.first()
            repCounter.setSensitivity(initial.sensitivity)
            _reviewOverlayEnabled.value = BuildConfig.DETECTOR_REVIEW && initial.reviewOverlayEnabled
            _telemetryRecordEnabled.value = BuildConfig.DETECTOR_REVIEW && initial.telemetryRecordingEnabled
            repCounter.setDiagnosticsEnabled(BuildConfig.DETECTOR_REVIEW && initial.reviewOverlayEnabled)
            if (initial.onboarded) {
                val needsName = initial.profileName.isBlank() ||
                    ProfileDefaults.isLegacyGeneratedName(initial.profileName)
                if (needsName) {
                    // Never wait for a profile-name migration write before showing Home.
                    val generated = ProfileDefaults.generateName(Random(System.currentTimeMillis()))
                    viewModelScope.launch {
                        settingsRepository.setProfile(generated, initial.profilePhoto)
                    }
                }
            }
            setNavStack(listOf(if (initial.onboarded) Screen.Home else Screen.Onboarding))
            if (initial.trackingSince.isBlank()) {
                // Fresh installs start tracking today. Upgrading from a pre-calendar build has no
                // saved start date yet, so anchor it at the earliest existing workout to keep old
                // months reachable instead of hiding them behind today's date.
                val earliest = withContext(Dispatchers.IO) {
                    workoutRepository.workouts.first()
                        .mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
                        .minOrNull()
                }
                settingsRepository.setTrackingSince((earliest ?: LocalDate.now()).toString())
            }
        }
        viewModelScope.launch {
            val sessions = withContext(Dispatchers.IO) {
                runCatching { TelemetryStore.listSessions(container.appContext) }.getOrDefault(emptyList())
            }
            _telemetryState.update { it.copy(sessions = sessions) }
        }
        seedJob = viewModelScope.launch {
            val initialSettings = settingsRepository.settings.first()
            seenAchievementKeys = initialSettings.achievementSeenKeys.toMutableSet()
            // Seed historical unlocks once so an app update does not replay old achievements.
            if (seenAchievementKeys.isEmpty()) {
                val (storedWorkouts, storedFreezes) = withContext(Dispatchers.IO) {
                    workoutRepository.workouts.first() to streakFreezeRepository.getAll()
                }
                // Only history that existed at launch is historical; a workout finished while
                // seeding is still new and must keep its celebration.
                val historical = storedWorkouts.filter { it.completedAt <= launchAtMs }
                val historicalFreezes = storedFreezes.filter { it.createdAt <= launchAtMs }
                if (historical.isNotEmpty()) {
                    // Let the launch frame and home count-up settle before scanning old history.
                    delay(1_200L)
                    seedSeenAchievements(historical, historicalFreezes, initialSettings)
                }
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

    fun completeOnboarding(optIn: Boolean, name: String = "", photo: String = "") {
        val random = Random(System.currentTimeMillis())
        val resolvedName = ProfileDefaults.resolveName(name, random)
        viewModelScope.launch {
            val storedPhoto = if (photo.isBlank()) {
                ""
            } else {
                withContext(Dispatchers.IO) { ProfilePhotoStore.import(container.appContext, photo) }.orEmpty()
            }
            settingsRepository.completeOnboarding(optIn, resolvedName, storedPhoto)
            globalRepository.onOptInChanged(optIn)
            setNavStack(listOf(Screen.Home))
        }
    }

    fun updateProfile(name: String, photo: String) {
        val random = Random(System.currentTimeMillis())
        val resolvedName = ProfileDefaults.resolveName(name, random)
        viewModelScope.launch {
            val previous = settingsRepository.settings.first().profilePhoto
            val storedPhoto = when {
                photo.isBlank() -> ""
                photo == previous -> previous
                else -> withContext(Dispatchers.IO) {
                    ProfilePhotoStore.import(container.appContext, photo)
                } ?: previous
            }
            settingsRepository.setProfile(resolvedName, storedPhoto)
            if (previous.isNotBlank() && previous != storedPhoto) {
                withContext(Dispatchers.IO) { ProfilePhotoStore.delete(container.appContext, previous) }
            }
        }
    }

    fun addStreakFreeze(startDate: LocalDate, endDate: LocalDate, reason: String) {
        if (endDate.isBefore(startDate)) return
        val today = LocalDate.now()
        val latestAllowed = today.minusDays(1)
        val safeEnd = if (endDate.isAfter(latestAllowed)) latestAllowed else endDate
        if (safeEnd.isBefore(startDate)) return
        viewModelScope.launch {
            val added = streakFreezeRepository.add(startDate, safeEnd, reason)
            val updatedFreezes = (freezes.value + added).distinctBy { it.id }
            reviewNewAchievements(workouts.value, updatedFreezes, settings.value)
        }
    }

    fun removeStreakFreeze(id: String) {
        viewModelScope.launch { streakFreezeRepository.remove(id) }
    }

    fun dismissCelebration() {
        _celebrations.update { current -> current.drop(1) }
    }

    fun openHistory(tab: ProfileTab = ProfileTab.ACHIEVEMENTS) {
        val target = Screen.History(tab)
        if (_navStack.value.lastOrNull() == target) return
        _profileLaunch.update { ProfileLaunch(id = it.id + 1, tab = tab) }
        updateNavStack { stack -> stack + target }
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
        recordTelemetryEvent("sensitivity_changed", "sensitivity=${value.storageValue}")
        viewModelScope.launch { settingsRepository.setSensitivity(value) }
    }

    /** Temporary detector-review controls. Debug builds only. */
    fun setReviewOverlayEnabled(enabled: Boolean) {
        _reviewOverlayEnabled.value = enabled
        repCounter.setDiagnosticsEnabled(enabled)
        viewModelScope.launch { settingsRepository.setReviewOverlayEnabled(enabled) }
    }

    fun setTelemetryRecordingEnabled(enabled: Boolean) {
        _telemetryRecordEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setTelemetryRecordingEnabled(enabled) }
    }

    /** Enables the review overlay and telemetry recording, then starts a workout immediately. */
    fun startReviewWorkout() {
        if (!BuildConfig.DETECTOR_REVIEW) return
        setReviewOverlayEnabled(true)
        setTelemetryRecordingEnabled(true)
        startWorkout()
    }

    fun clearTelemetryMessage() {
        _telemetryMessage.value = null
    }

    fun exportTelemetry(sessionFileName: String, uri: Uri) {
        viewModelScope.launch {
            _telemetryMessage.value = null
            val message = try {
                val text = withContext(Dispatchers.IO) {
                    TelemetryStore.readSession(container.appContext, sessionFileName)
                        ?: throw IllegalStateException("session not found")
                }
                withContext(Dispatchers.IO) {
                    val resolver = container.appContext.contentResolver
                    val stream = try {
                        resolver.openOutputStream(uri, "wt")
                    } catch (_: Exception) {
                        resolver.openOutputStream(uri, "w")
                    } ?: throw IllegalStateException("couldn't open the selected file")
                    stream.use { output ->
                        output.write(text.toByteArray(Charsets.UTF_8))
                        output.flush()
                    }
                }
                "telemetry exported: $sessionFileName"
            } catch (error: Exception) {
                "couldn't export telemetry: ${error.message ?: "unknown error"}"
            }
            _telemetryMessage.value = message
        }
    }

    fun deleteTelemetrySessions() {
        viewModelScope.launch {
            val sessions = withContext(Dispatchers.IO) {
                runCatching {
                    TelemetryStore.deleteAll(container.appContext)
                    TelemetryStore.listSessions(container.appContext)
                }.getOrDefault(emptyList())
            }
            _telemetryState.update { it.copy(sessions = sessions, lastSavedFileName = null) }
        }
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
            streakFreezeRepository.clear()
            seenAchievementKeys.clear()
            _celebrations.value = emptyList()
            // A reset starts a fresh tracking window: calendar restarts today and local
            // shared-reps stats return to zero. Already accepted global reps stay counted.
            settingsRepository.resetTrackingState(LocalDate.now().toString())
            settingsRepository.clearAchievementsSeen()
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
                streakFreezeRepository.clear()
                settingsRepository.setTrackingSince(effective.toString())
                seedSeenAchievements(payload.workouts, emptyList(), settingsRepository.settings.first())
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
                streakFreezeRepository.clear()
                settingsRepository.setTrackingSince(effective.toString())
                seedSeenAchievements(payload.workouts, emptyList(), settingsRepository.settings.first())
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
        lastFaceFrame = null
        _summary.value = null
        val session = ActiveWorkout(
            id = UUID.randomUUID().toString(),
            startedAt = System.currentTimeMillis(),
            preparing = true,
            prepareRemainingMs = PREPARE_DURATION_MS,
        )
        _active.value = session
        startTelemetryLocked(session, settings.value.sensitivity)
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
            recordTelemetryEvent("resumed", "calibration_reset")
        } else {
            _active.value = session.copy(paused = true)
            repCounter.reset()
            recordTelemetryEvent("paused", "calibration_reset")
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
        recordTelemetryEvent("prepare_skipped", "calibration_reset")
    }

    /** Camera preview/pipeline availability changed (permission, toggle, binding failure). */
    @Synchronized
    fun setCameraEnabled(enabled: Boolean) {
        if (!enabled) {
            repCounter.disable()
            recordTelemetryEvent("camera_off")
            return
        }
        val session = _active.value
        recordTelemetryEvent("camera_on")
        if (session != null && !session.paused && !session.resting && !session.preparing) {
            repCounter.reset()
            recordTelemetryEvent("calibration_reset", "camera_on")
        }
    }

    /** Called from the full-edition camera analyzer with numeric frame metadata. */
    @Synchronized
    fun onFaceFrame(frame: FaceFrameInfo) {
        lastFaceFrame = frame
    }

    /** Called from the camera analyzer (ML Kit success/failure listener on the main thread). */
    @Synchronized
    fun onFaceSample(faceFound: Boolean, scale: Float, timestampMs: Long) {
        val session = _active.value ?: return
        if (session.paused || session.resting || session.preparing) return
        val sample = repCounter.onSampleDetailed(faceFound, scale, timestampMs)
        if (sample.repCounted) incrementRepsLocked(1)
        if (telemetryRecorder.isRecording) {
            val updated = _active.value ?: session
            val frame = lastFaceFrame?.takeIf { it.timestampMs == timestampMs }
            telemetryRecorder.recordSample(sample, frame, updated.setNumber, updated.currentReps)
            if (sample.repCounted) {
                telemetryRecorder.recordEvent(
                    type = "rep_counted",
                    timestampMs = timestampMs,
                    detail = "set=${updated.setNumber};currentReps=${updated.currentReps};" +
                        "baseline=${sample.baseline};smoothedRatio=${sample.smoothedRatio};rawRatio=${sample.rawRatio}",
                )
            }
            if (_reviewOverlayEnabled.value) {
                _recordingSampleCount.value = telemetryRecorder.sampleCount
            }
        }
    }

    /** Manual "+1". Allowed while paused; ignored during rest or when no workout is active. */
    @Synchronized
    fun addManualRep() {
        incrementRepsLocked(1)
        _active.value?.let { session ->
            recordTelemetryEvent(
                "manual_rep",
                "set=${session.setNumber};currentReps=${session.currentReps}",
            )
        }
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
        recordTelemetryEvent(
            "set_finished",
            "set=${session.setNumber};reps=${session.currentReps}",
        )
        _active.value = session.copy(
            completedSets = session.completedSets + session.currentReps,
            currentReps = 0,
            setNumber = session.setNumber + 1,
            resting = true,
            restRemainingMs = REST_DURATION_MS,
        )
        repCounter.reset()
        recordTelemetryEvent("calibration_reset", "restarted_after_set")
    }

    @Synchronized
    fun addRestTime() {
        val session = _active.value ?: return
        if (!session.resting) return
        _active.value = session.copy(restRemainingMs = session.restRemainingMs + REST_DURATION_MS)
        recordTelemetryEvent("rest_extended", "restRemainingMs=${session.restRemainingMs + REST_DURATION_MS}")
    }

    @Synchronized
    fun skipRest() {
        val session = _active.value ?: return
        if (!session.resting) return
        recordTelemetryEvent("rest_skipped", "restMs=${session.restMs}")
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
        recordTelemetryEvent("next_set_started", "set=${session.setNumber};calibration_reset")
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
                recordTelemetryEvent("counting_started", "calibration_reset")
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
                recordTelemetryEvent("rest_finished", "restMs=$restMs")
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
        finishTelemetryLocked("user_finish", totalReps)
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
        reviewNewAchievements(workouts.value + workout, freezes.value, settings.value)
        _summary.value = WorkoutSummary(workout = workout, isPersonalBest = personalBest)
        setNavStack(listOf(Screen.Home, Screen.Summary(workout.id)))

        viewModelScope.launch {
            val optIn = settings.value.globalOptIn
            workoutRepository.saveWorkout(workout, queueContribution = optIn)
            refreshHeatmapWidget()
            if (optIn) globalRepository.requestDrain()
        }
    }

    private fun computeAchievements(
        workouts: List<Workout>,
        freezes: List<StreakFreeze>,
        settings: Settings,
    ): AchievementSummary = AchievementCalculator.compute(
        workouts = workouts,
        freezes = freezes,
        trackingSince = settings.trackingSince.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        today = LocalDate.now(),
        weekStart = settings.weekStart,
        sharedWorkoutDates = settings.sharedWorkoutDates,
    )

    private fun reviewNewAchievements(
        workouts: List<Workout>,
        freezes: List<StreakFreeze>,
        settings: Settings,
    ) {
        viewModelScope.launch {
            reviewMutex.withLock {
                seedJob.join()
                val summary = withContext(Dispatchers.Default) {
                    computeAchievements(workouts, freezes, settings)
                }
                val newUnlocks = AchievementCalculator.newUnlocks(summary, seenAchievementKeys)
                if (newUnlocks.isEmpty()) return@withLock
                val newKeys = newUnlocks.map { it.key }.toSet()
                seenAchievementKeys.addAll(newKeys)
                val ordered = newUnlocks.sortedWith(
                    compareBy<AchievementUnlock> { if (it.major) 0 else 1 }
                        .thenBy { if (it.threshold != null) 0 else 1 }
                        .thenBy { it.date }
                        .thenBy { it.key },
                )
                // Queue one celebration overlay per unlock so multiple unlocks animate in sequence.
                val celebrations = ordered.map { AchievementCelebration(it) }
                _celebrations.update { current ->
                    val existing = current.map { it.animationKey }.toSet()
                    current + celebrations.filter { it.animationKey !in existing }
                }
                settingsRepository.markAchievementsSeen(newKeys)
            }
        }
    }

    private suspend fun seedSeenAchievements(
        workouts: List<Workout>,
        freezes: List<StreakFreeze>,
        settings: Settings,
    ) {
        val summary = withContext(Dispatchers.Default) {
            computeAchievements(workouts, freezes, settings)
        }
        val keys = summary.unlocks.map { it.key }.toSet()
        if (keys.isEmpty()) return
        seenAchievementKeys.addAll(keys)
        settingsRepository.markAchievementsSeen(keys)
    }

    private fun startTelemetryLocked(session: ActiveWorkout, sensitivity: Sensitivity) {
        if (!BuildConfig.DETECTOR_REVIEW || !_telemetryRecordEnabled.value) return
        val context = container.appContext
        val profile = runCatching { CameraPerformanceProbe.preferredProfile(context) }.getOrNull()
        val nowElapsed = SystemClock.elapsedRealtime()
        val meta = TelemetrySessionMeta(
            sessionId = session.id,
            startedAtWallMs = System.currentTimeMillis(),
            startedAtElapsedMs = nowElapsed,
            appVersion = BuildConfig.APP_VERSION_LABEL,
            deviceManufacturer = Build.MANUFACTURER.orEmpty(),
            deviceModel = Build.MODEL.orEmpty(),
            androidSdk = Build.VERSION.SDK_INT,
            sensitivity = sensitivity.storageValue,
            downRatio = sensitivity.downRatio,
            upRatio = sensitivity.upRatio,
            confirmFrames = sensitivity.confirmFrames,
            confirmMinMs = sensitivity.confirmMinMs,
            cooldownMs = sensitivity.cooldownMs,
            analysisWidth = profile?.analysisWidth ?: 0,
            analysisHeight = profile?.analysisHeight ?: 0,
            probeSamplesPerSecond = profile?.samplesPerSecond ?: 0f,
        )
        if (telemetryRecorder.start(meta)) {
            telemetryRecorder.recordEvent("workout_started", nowElapsed, "sensitivity=${sensitivity.storageValue}")
            _telemetryState.update { it.copy(recording = true) }
            _recordingSampleCount.value = 0
        }
    }

    private fun recordTelemetryEvent(type: String, detail: String = "") {
        if (telemetryRecorder.isRecording) {
            telemetryRecorder.recordEvent(type, SystemClock.elapsedRealtime(), detail)
        }
    }

    private fun finishTelemetryLocked(reason: String, totalReps: Int) {
        if (!telemetryRecorder.isRecording) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        telemetryRecorder.recordEvent("workout_finished", nowElapsed, "reason=$reason;totalReps=$totalReps")
        val completed = telemetryRecorder.stop(nowElapsed, nowWall) ?: return
        _telemetryState.update { it.copy(recording = false) }
        _recordingSampleCount.value = 0
        val context = container.appContext
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching { TelemetryStore.saveSession(context, completed) }.getOrNull()
            val sessions = runCatching { TelemetryStore.listSessions(context) }.getOrDefault(emptyList())
            _telemetryState.update { state ->
                state.copy(
                    sessions = sessions,
                    lastSavedFileName = saved?.fileName ?: state.lastSavedFileName,
                )
            }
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

private data class AchievementSettingsInput(
    val trackingSince: String,
    val weekStart: WeekStart,
    val sharedWorkoutDates: List<LocalDate>,
)

private data class HeatmapSettingsInput(
    val trackingSince: String,
    val weekStart: WeekStart,
)

private fun emptyHeatmap(): PushupHeatmap = HeatmapCalculator.compute(
    workouts = emptyList(),
    today = LocalDate.now(),
    scrollableHistory = true,
)

class MainViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(container) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
