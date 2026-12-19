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
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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
            remindersEnabled = this[Keys.REMINDERS_ENABLED] ?: false,
            reminderMinutes = (this[Keys.REMINDER_MINUTES] ?: DEFAULT_REMINDER_MINUTES).coerceIn(0, 1439),
            globalOptIn = this[Keys.GLOBAL_OPT_IN] ?: false,
            deviceId = this[Keys.DEVICE_ID] ?: "",
            serverUrl = if (storedUrl.isNullOrBlank()) defaultServerUrl else storedUrl,
            sharedReps = (this[Keys.SHARED_REPS] ?: 0).coerceAtLeast(0),
            cachedGlobalTotal = this[Keys.CACHED_GLOBAL_TOTAL],
            cachedGlobalToday = this[Keys.CACHED_GLOBAL_TODAY],
            cachedGlobalWorkoutsToday = this[Keys.CACHED_GLOBAL_WORKOUTS_TODAY],
            cachedGlobalAt = this[Keys.CACHED_GLOBAL_AT],
        )
    }

    /** Creates the random install ID and persists the default server URL on first run. */
    suspend fun ensureDefaults() {
        dataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_ID].isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = UUID.randomUUID().toString()
            }
            if (prefs[Keys.SERVER_URL].isNullOrBlank() && defaultServerUrl.isNotBlank()) {
                prefs[Keys.SERVER_URL] = defaultServerUrl
            }
        }
    }

    suspend fun completeOnboarding(optIn: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDED] = true
            prefs[Keys.GLOBAL_OPT_IN] = optIn
        }
    }

    suspend fun setOnboarded(value: Boolean) = edit { it[Keys.ONBOARDED] = value }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.storageValue }

    suspend fun setSensitivity(value: Sensitivity) = edit { it[Keys.SENSITIVITY] = value.storageValue }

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
