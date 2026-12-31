package com.attendiq.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.attendIqPrefs: DataStore<Preferences> by preferencesDataStore(name = "attendiq_prefs")

data class AppPreferences(
    val darkMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK, AMOLED
    val dynamicColor: Boolean = false,
    val accentPalette: String = "INDIGO", // INDIGO, TEAL, EMERALD, CRIMSON, AMBER, VIOLET
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val autoLockMinutes: Int = 1,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStart: String = "22:30",
    val quietHoursEnd: String = "07:00",
    val hiddenDashboardCardsCsv: String = "",
    val dashboardCardOrderCsv: String = "",
    val customUploadLimitMb: Int = 10,
    val calendarSyncEnabled: Boolean = false,
    val lastSyncTimestamp: String = "Local-only mode"
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val AUTO_LOCK_MIN = intPreferencesKey("auto_lock_min")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START = stringPreferencesKey("quiet_hours_start")
        val QUIET_END = stringPreferencesKey("quiet_hours_end")
        val HIDDEN_CARDS = stringPreferencesKey("hidden_dashboard_cards")
        val CARD_ORDER = stringPreferencesKey("dashboard_card_order")
        val UPLOAD_LIMIT_MB = intPreferencesKey("custom_upload_limit_mb")
        val CALENDAR_SYNC = booleanPreferencesKey("calendar_sync_enabled")
        val LAST_SYNC = stringPreferencesKey("last_sync")
    }

    val preferences: Flow<AppPreferences> = context.attendIqPrefs.data.map { p ->
        AppPreferences(
            darkMode = p[Keys.DARK_MODE] ?: "SYSTEM",
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            accentPalette = p[Keys.ACCENT_PALETTE] ?: "INDIGO",
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
            biometricLockEnabled = p[Keys.BIOMETRIC_LOCK] ?: false,
            autoLockMinutes = p[Keys.AUTO_LOCK_MIN] ?: 1,
            quietHoursEnabled = p[Keys.QUIET_ENABLED] ?: true,
            quietHoursStart = p[Keys.QUIET_START] ?: "22:30",
            quietHoursEnd = p[Keys.QUIET_END] ?: "07:00",
            hiddenDashboardCardsCsv = p[Keys.HIDDEN_CARDS] ?: "",
            dashboardCardOrderCsv = p[Keys.CARD_ORDER] ?: "",
            customUploadLimitMb = (p[Keys.UPLOAD_LIMIT_MB] ?: 10).coerceIn(1, 20),
            calendarSyncEnabled = p[Keys.CALENDAR_SYNC] ?: false,
            lastSyncTimestamp = p[Keys.LAST_SYNC] ?: "Local-only mode"
        )
    }

    suspend fun setDarkMode(mode: String) { context.attendIqPrefs.edit { it[Keys.DARK_MODE] = mode } }
    suspend fun setDynamicColor(enabled: Boolean) { context.attendIqPrefs.edit { it[Keys.DYNAMIC_COLOR] = enabled } }
    suspend fun setAccentPalette(palette: String) { context.attendIqPrefs.edit { it[Keys.ACCENT_PALETTE] = palette } }
    suspend fun setHaptics(enabled: Boolean) { context.attendIqPrefs.edit { it[Keys.HAPTICS] = enabled } }
    suspend fun setReducedMotion(enabled: Boolean) { context.attendIqPrefs.edit { it[Keys.REDUCED_MOTION] = enabled } }
    suspend fun setBiometricLock(enabled: Boolean) { context.attendIqPrefs.edit { it[Keys.BIOMETRIC_LOCK] = enabled } }
    suspend fun setAutoLockMinutes(minutes: Int) { context.attendIqPrefs.edit { it[Keys.AUTO_LOCK_MIN] = minutes } }
    suspend fun setQuietHours(enabled: Boolean, start: String, end: String) {
        context.attendIqPrefs.edit {
            it[Keys.QUIET_ENABLED] = enabled
            it[Keys.QUIET_START] = start
            it[Keys.QUIET_END] = end
        }
    }
    suspend fun setHiddenDashboardCards(csv: String) { context.attendIqPrefs.edit { it[Keys.HIDDEN_CARDS] = csv } }
    suspend fun setDashboardCardOrder(csv: String) { context.attendIqPrefs.edit { it[Keys.CARD_ORDER] = csv } }
    suspend fun setUploadLimitMb(mb: Int) { context.attendIqPrefs.edit { it[Keys.UPLOAD_LIMIT_MB] = mb.coerceIn(1, 20) } }
    suspend fun setCalendarSyncEnabled(enabled: Boolean) { context.attendIqPrefs.edit { it[Keys.CALENDAR_SYNC] = enabled } }
    suspend fun setLastSync(label: String) { context.attendIqPrefs.edit { it[Keys.LAST_SYNC] = label } }
}
