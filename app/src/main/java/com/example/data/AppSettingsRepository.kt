package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dawnSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dawn_settings"
)

data class AppSettings(
    val preAlarmNotificationEnabled: Boolean = true,
    val preAlarmLeadMinutes: Int = DEFAULT_PRE_ALARM_LEAD_MINUTES
) {
    companion object {
        const val DEFAULT_PRE_ALARM_LEAD_MINUTES = 30
        const val MIN_PRE_ALARM_LEAD_MINUTES = 5
        const val MAX_PRE_ALARM_LEAD_MINUTES = 120
    }
}

class AppSettingsRepository(private val context: Context) {

    private val dataStore = context.dawnSettingsDataStore

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            preAlarmNotificationEnabled = prefs[KEY_PRE_ALARM_ENABLED] ?: true,
            preAlarmLeadMinutes = (prefs[KEY_PRE_ALARM_LEAD_MINUTES]
                ?: AppSettings.DEFAULT_PRE_ALARM_LEAD_MINUTES)
                .coerceIn(
                    AppSettings.MIN_PRE_ALARM_LEAD_MINUTES,
                    AppSettings.MAX_PRE_ALARM_LEAD_MINUTES
                )
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun setPreAlarmNotificationEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_PRE_ALARM_ENABLED] = enabled
        }
    }

    suspend fun setPreAlarmLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            AppSettings.MIN_PRE_ALARM_LEAD_MINUTES,
            AppSettings.MAX_PRE_ALARM_LEAD_MINUTES
        )
        dataStore.edit { prefs ->
            prefs[KEY_PRE_ALARM_LEAD_MINUTES] = clamped
        }
    }

    private companion object {
        val KEY_PRE_ALARM_ENABLED = booleanPreferencesKey("pre_alarm_notification_enabled")
        val KEY_PRE_ALARM_LEAD_MINUTES = intPreferencesKey("pre_alarm_lead_minutes")
    }
}
