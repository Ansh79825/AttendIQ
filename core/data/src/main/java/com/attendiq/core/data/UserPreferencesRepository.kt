package com.attendiq.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.attendIqPrefs: DataStore<Preferences> by preferencesDataStore(name = "attendiq_prefs")

data class AppPreferences(
    val darkMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val dynamicColor: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lastSyncTimestamp: String = "Local-only mode"
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val LAST_SYNC = stringPreferencesKey("last_sync")
    }

    val preferences: Flow<AppPreferences> = context.attendIqPrefs.data.map { p ->
        AppPreferences(
            darkMode = p[Keys.DARK_MODE] ?: "SYSTEM",
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            lastSyncTimestamp = p[Keys.LAST_SYNC] ?: "Local-only mode"
        )
    }

    suspend fun setDarkMode(mode: String) {
        context.attendIqPrefs.edit { it[Keys.DARK_MODE] = mode }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.attendIqPrefs.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.attendIqPrefs.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setLastSync(label: String) {
        context.attendIqPrefs.edit { it[Keys.LAST_SYNC] = label }
    }
}
