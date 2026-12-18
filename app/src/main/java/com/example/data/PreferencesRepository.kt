package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ourhome_prefs")

data class AppPreferences(
    val defaultLeadHours: Long = 2L,
    val autoDailySheetBackup: Boolean = true,
    val lastLocalBackupMillis: Long = 0L,
    val pushAlertsEnabled: Boolean = true,
    val darkModeOverride: Boolean? = null
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_LEAD_HOURS = longPreferencesKey("default_lead_hours")
        val AUTO_DAILY_BACKUP = booleanPreferencesKey("auto_daily_backup")
        val LAST_LOCAL_BACKUP_MILLIS = longPreferencesKey("last_local_backup_millis")
        val PUSH_ALERTS_ENABLED = booleanPreferencesKey("push_alerts_enabled")
        val DARK_MODE_OVERRIDE = booleanPreferencesKey("dark_mode_override")
        val HAS_DARK_MODE_OVERRIDE = booleanPreferencesKey("has_dark_mode_override")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val hasDarkOverride = prefs[Keys.HAS_DARK_MODE_OVERRIDE] ?: false
        val darkOverride = if (hasDarkOverride) prefs[Keys.DARK_MODE_OVERRIDE] else null
        AppPreferences(
            defaultLeadHours = prefs[Keys.DEFAULT_LEAD_HOURS] ?: 2L,
            autoDailySheetBackup = prefs[Keys.AUTO_DAILY_BACKUP] ?: true,
            lastLocalBackupMillis = prefs[Keys.LAST_LOCAL_BACKUP_MILLIS] ?: 0L,
            pushAlertsEnabled = prefs[Keys.PUSH_ALERTS_ENABLED] ?: true,
            darkModeOverride = darkOverride
        )
    }

    suspend fun setDefaultLeadHours(hours: Long) {
        context.dataStore.edit { it[Keys.DEFAULT_LEAD_HOURS] = hours.coerceIn(1L, 72L) }
    }

    suspend fun setAutoDailyBackup(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DAILY_BACKUP] = enabled }
    }

    suspend fun setLastLocalBackupMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_LOCAL_BACKUP_MILLIS] = millis }
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PUSH_ALERTS_ENABLED] = enabled }
    }

    suspend fun setDarkModeOverride(dark: Boolean?) {
        context.dataStore.edit { prefs ->
            if (dark == null) {
                prefs[Keys.HAS_DARK_MODE_OVERRIDE] = false
                prefs.remove(Keys.DARK_MODE_OVERRIDE)
            } else {
                prefs[Keys.HAS_DARK_MODE_OVERRIDE] = true
                prefs[Keys.DARK_MODE_OVERRIDE] = dark
            }
        }
    }
}
