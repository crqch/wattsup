package com.wattsup.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wattsup.app.domain.GlobalSnapshot
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.WeekStart
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * DataStore-backed preferences: onboarding, appearance, counting, reminders, opt-in state and the
 * cached global snapshot. Also owns the random install ID (no accounts, no hardware identifiers).
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val defaultServerUrl: String,
    scope: CoroutineScope,
) {
    private object Keys {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SENSITIVITY = stringPreferencesKey("sensitivity")
        val WEEK_START = stringPreferencesKey("week_start")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val TRACKING_SINCE = stringPreferencesKey("tracking_since")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_MINUTES = intPreferencesKey("reminder_minutes")
        val GLOBAL_OPT_IN = booleanPreferencesKey("global_opt_in")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val SERVER_URL = stringPreferencesKey("server_url")
        val SHARED_REPS = intPreferencesKey("shared_reps")
        val CACHED_GLOBAL_TOTAL = longPreferencesKey("cached_global_total")
        val CACHED_GLOBAL_TODAY = longPreferencesKey("cached_global_today")
        val CACHED_GLOBAL_WORKOUTS_TODAY = longPreferencesKey("cached_global_workouts_today")
        val CACHED_GLOBAL_AT = longPreferencesKey("cached_global_at")
        val REVIEW_OVERLAY_ENABLED = booleanPreferencesKey("review_overlay_enabled")
        val TELEMETRY_RECORDING_ENABLED = booleanPreferencesKey("telemetry_recording_enabled")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_PHOTO = stringPreferencesKey("profile_photo")
        val SHARED_WORKOUT_DATES = stringPreferencesKey("shared_workout_dates")
        val ACHIEVEMENT_SEEN_KEYS = stringPreferencesKey("achievement_seen_keys")
    }

    init {
        scope.launch { ensureDefaults() }
    }

    val settings: Flow<Settings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toSettings() }

    private fun Preferences.toSettings(): Settings {
        val storedUrl = this[Keys.SERVER_URL]?.trim()?.trimEnd('/')
        return Settings(
            onboarded = this[Keys.ONBOARDED] ?: false,
            themeMode = ThemeMode.from(this[Keys.THEME_MODE]),
            sensitivity = Sensitivity.from(this[Keys.SENSITIVITY]),
            weekStart = WeekStart.from(this[Keys.WEEK_START]),
            hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: true,
            remindersEnabled = this[Keys.REMINDERS_ENABLED] ?: false,
            reminderMinutes = (this[Keys.REMINDER_MINUTES] ?: DEFAULT_REMINDER_MINUTES).coerceIn(0, 1439),
            globalOptIn = this[Keys.GLOBAL_OPT_IN] ?: false,
            deviceId = this[Keys.DEVICE_ID] ?: "",
            serverUrl = if (storedUrl.isNullOrBlank()) defaultServerUrl else storedUrl,
            sharedReps = (this[Keys.SHARED_REPS] ?: 0).coerceAtLeast(0),
            trackingSince = this[Keys.TRACKING_SINCE] ?: "",
            cachedGlobalTotal = this[Keys.CACHED_GLOBAL_TOTAL],
            cachedGlobalToday = this[Keys.CACHED_GLOBAL_TODAY],
            cachedGlobalWorkoutsToday = this[Keys.CACHED_GLOBAL_WORKOUTS_TODAY],
            cachedGlobalAt = this[Keys.CACHED_GLOBAL_AT],
            reviewOverlayEnabled = this[Keys.REVIEW_OVERLAY_ENABLED] ?: false,
            telemetryRecordingEnabled = this[Keys.TELEMETRY_RECORDING_ENABLED] ?: false,
            profileName = this[Keys.PROFILE_NAME]?.trim().orEmpty(),
            profilePhoto = this[Keys.PROFILE_PHOTO]?.trim().orEmpty(),
            sharedWorkoutDates = parseDateList(this[Keys.SHARED_WORKOUT_DATES].orEmpty()),
            achievementSeenKeys = parseKeySet(this[Keys.ACHIEVEMENT_SEEN_KEYS].orEmpty()),
        )
    }

    private fun parseDateList(raw: String): List<LocalDate> =
        if (raw.isBlank()) {
            emptyList()
        } else {
            raw.split(',').mapNotNull { part ->
                runCatching { LocalDate.parse(part.trim()) }.getOrNull()
            }
        }

    private fun parseKeySet(raw: String): Set<String> =
        if (raw.isBlank()) emptySet() else raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /**
     * Creates the random install ID, persists the default server URL and picks a locale-matching
     * week start on first run. The tracking start date is initialized by the ViewModel once it can
     * see existing workouts, so upgrading from 0.1.0 keeps earlier history visible in the calendar.
     */
    suspend fun ensureDefaults() {
        // Read first: on normal starts every default already exists, so skip the write transaction
        // that would otherwise contend with the first settings read at launch.
        val current = dataStore.data.first()
        val needsDevice = current[Keys.DEVICE_ID].isNullOrBlank()
        val needsServer = current[Keys.SERVER_URL].isNullOrBlank() && defaultServerUrl.isNotBlank()
        val needsWeek = current[Keys.WEEK_START].isNullOrBlank()
        if (!needsDevice && !needsServer && !needsWeek) return
        dataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_ID].isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = UUID.randomUUID().toString()
            }
            if (prefs[Keys.SERVER_URL].isNullOrBlank() && defaultServerUrl.isNotBlank()) {
                prefs[Keys.SERVER_URL] = defaultServerUrl
            }
            if (prefs[Keys.WEEK_START].isNullOrBlank()) {
                prefs[Keys.WEEK_START] = WeekStart.forLocale().storageValue
            }
        }
    }

    suspend fun completeOnboarding(optIn: Boolean, name: String = "", photo: String = "") {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDED] = true
            prefs[Keys.GLOBAL_OPT_IN] = optIn
            if (name.isNotBlank()) prefs[Keys.PROFILE_NAME] = name.trim()
            if (photo.isNotBlank()) prefs[Keys.PROFILE_PHOTO] = photo.trim()
        }
    }

    suspend fun setProfile(name: String, photo: String) {
        dataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = name.trim()
            prefs[Keys.PROFILE_PHOTO] = photo.trim()
        }
    }

    suspend fun markAchievementsSeen(keys: Set<String>) {
        if (keys.isEmpty()) return
        dataStore.edit { prefs ->
            val merged = parseKeySet(prefs[Keys.ACHIEVEMENT_SEEN_KEYS].orEmpty()) + keys
            prefs[Keys.ACHIEVEMENT_SEEN_KEYS] = merged.sorted().joinToString(",")
        }
    }

    suspend fun clearAchievementsSeen() {
        dataStore.edit { it.remove(Keys.ACHIEVEMENT_SEEN_KEYS) }
    }

    suspend fun recordSharedContribution(reps: Int, localDate: String) {
        if (reps <= 0) return
        dataStore.edit { prefs ->
            prefs[Keys.SHARED_REPS] = ((prefs[Keys.SHARED_REPS] ?: 0) + reps).coerceAtLeast(0)
            val existing = prefs[Keys.SHARED_WORKOUT_DATES].orEmpty()
            if (localDate.isNotBlank()) {
                prefs[Keys.SHARED_WORKOUT_DATES] = if (existing.isBlank()) localDate else "$existing,$localDate"
            }
        }
    }

    suspend fun setOnboarded(value: Boolean) = edit { it[Keys.ONBOARDED] = value }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.storageValue }

    suspend fun setSensitivity(value: Sensitivity) = edit { it[Keys.SENSITIVITY] = value.storageValue }

    suspend fun setWeekStart(value: WeekStart) = edit { it[Keys.WEEK_START] = value.storageValue }

    suspend fun setHapticsEnabled(enabled: Boolean) = edit { it[Keys.HAPTICS_ENABLED] = enabled }

    suspend fun setReviewOverlayEnabled(enabled: Boolean) = edit { it[Keys.REVIEW_OVERLAY_ENABLED] = enabled }

    suspend fun setTelemetryRecordingEnabled(enabled: Boolean) =
        edit { it[Keys.TELEMETRY_RECORDING_ENABLED] = enabled }

    suspend fun setTrackingSince(isoDate: String) = edit { it[Keys.TRACKING_SINCE] = isoDate }

    /** Clear-history reset: calendar restarts today and the local shared-reps counter returns to 0. */
    suspend fun resetTrackingState(todayIso: String) {
        dataStore.edit { prefs ->
            prefs[Keys.TRACKING_SINCE] = todayIso
            prefs[Keys.SHARED_REPS] = 0
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) = edit { it[Keys.REMINDERS_ENABLED] = enabled }

    suspend fun setReminderMinutes(minutes: Int) = edit {
        it[Keys.REMINDER_MINUTES] = minutes.coerceIn(0, 1439)
    }

    suspend fun setGlobalOptIn(optIn: Boolean) = edit { it[Keys.GLOBAL_OPT_IN] = optIn }

    suspend fun setServerUrl(url: String) {
        val normalized = url.trim().trimEnd('/')
        dataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = normalized
            prefs.remove(Keys.CACHED_GLOBAL_TOTAL)
            prefs.remove(Keys.CACHED_GLOBAL_TODAY)
            prefs.remove(Keys.CACHED_GLOBAL_WORKOUTS_TODAY)
            prefs.remove(Keys.CACHED_GLOBAL_AT)
        }
    }

    suspend fun addSharedReps(reps: Int) {
        if (reps <= 0) return
        dataStore.edit { prefs ->
            prefs[Keys.SHARED_REPS] = ((prefs[Keys.SHARED_REPS] ?: 0) + reps).coerceAtLeast(0)
        }
    }

    suspend fun updateGlobalCache(snapshot: GlobalSnapshot, receivedAtMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.CACHED_GLOBAL_TOTAL] = snapshot.total
            prefs[Keys.CACHED_GLOBAL_TODAY] = snapshot.today
            prefs[Keys.CACHED_GLOBAL_WORKOUTS_TODAY] = snapshot.workoutsToday
            prefs[Keys.CACHED_GLOBAL_AT] = receivedAtMs
        }
    }

    suspend fun clearGlobalCache() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_GLOBAL_TOTAL)
            prefs.remove(Keys.CACHED_GLOBAL_TODAY)
            prefs.remove(Keys.CACHED_GLOBAL_WORKOUTS_TODAY)
            prefs.remove(Keys.CACHED_GLOBAL_AT)
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }

    companion object {
        const val DEFAULT_REMINDER_MINUTES = 7 * 60
    }
}
