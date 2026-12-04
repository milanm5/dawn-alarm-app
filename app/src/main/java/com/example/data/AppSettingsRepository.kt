package com.example.data

import android.content.Context
import android.text.format.DateFormat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dawnSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dawn_settings"
)

enum class MainThemeColor(val wireName: String, val label: String) {
    DEFAULT("default", "Default"),
    OBSIDIAN("obsidian", "Obsidian"),
    MIDNIGHT("midnight", "Midnight"),
    FOREST("forest", "Forest"),
    PLUM("plum", "Dusk"),
    ALABASTER("alabaster", "Daylight");

    companion object {
        fun fromWire(value: String?): MainThemeColor =
            entries.firstOrNull { it.wireName == value } ?: DEFAULT
    }
}

enum class AccentColor(val wireName: String, val label: String) {
    AMBER("amber", "Amber"),
    CORAL("coral", "Coral"),
    TEAL("teal", "Teal"),
    COBALT("cobalt", "Cobalt"),
    EMERALD("emerald", "Emerald"),
    LAVENDER("lavender", "Lavender");

    companion object {
        fun fromWire(value: String?): AccentColor =
            entries.firstOrNull { it.wireName == value } ?: AMBER
    }
}

enum class TimeFormatPreference(val wireName: String, val label: String) {
    SYSTEM("system", "Region default"),
    HOUR_12("12h", "AM / PM"),
    HOUR_24("24h", "24-hour");

    fun resolveIs24Hour(systemIs24Hour: Boolean): Boolean = when (this) {
        SYSTEM -> systemIs24Hour
        HOUR_12 -> false
        HOUR_24 -> true
    }

    fun resolveIs24Hour(context: Context): Boolean =
        resolveIs24Hour(DateFormat.is24HourFormat(context))

    companion object {
        fun fromWire(value: String?): TimeFormatPreference =
            entries.firstOrNull { it.wireName == value } ?: SYSTEM
    }
}

data class AppSettings(
    val preAlarmNotificationEnabled: Boolean = true,
    val preAlarmLeadMinutes: Int = DEFAULT_PRE_ALARM_LEAD_MINUTES,
    val mainThemeColor: MainThemeColor = MainThemeColor.DEFAULT,
    val accentColor: AccentColor = AccentColor.AMBER,
    val timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM
) {
    companion object {
        const val DEFAULT_PRE_ALARM_LEAD_MINUTES = 30
        const val MIN_PRE_ALARM_LEAD_MINUTES = 5
        const val MAX_PRE_ALARM_LEAD_MINUTES = 120
    }
}

class AppSettingsRepository(context: Context) {

    private val dataStore = context.dawnSettingsDataStore

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            preAlarmNotificationEnabled = prefs[KEY_PRE_ALARM_ENABLED] ?: true,
            preAlarmLeadMinutes = (prefs[KEY_PRE_ALARM_LEAD_MINUTES]
                ?: AppSettings.DEFAULT_PRE_ALARM_LEAD_MINUTES)
                .coerceIn(
                    AppSettings.MIN_PRE_ALARM_LEAD_MINUTES,
                    AppSettings.MAX_PRE_ALARM_LEAD_MINUTES
                ),
            mainThemeColor = MainThemeColor.fromWire(prefs[KEY_MAIN_THEME_COLOR]),
            accentColor = AccentColor.fromWire(prefs[KEY_ACCENT_COLOR]),
            timeFormatPreference = TimeFormatPreference.fromWire(prefs[KEY_TIME_FORMAT])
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

    suspend fun setMainThemeColor(color: MainThemeColor) {
        dataStore.edit { prefs ->
            prefs[KEY_MAIN_THEME_COLOR] = color.wireName
        }
    }

    suspend fun setAccentColor(color: AccentColor) {
        dataStore.edit { prefs ->
            prefs[KEY_ACCENT_COLOR] = color.wireName
        }
    }

    suspend fun setTimeFormatPreference(preference: TimeFormatPreference) {
        dataStore.edit { prefs ->
            prefs[KEY_TIME_FORMAT] = preference.wireName
        }
    }

    suspend fun resetThemeDefaults() {
        dataStore.edit { prefs ->
            prefs[KEY_MAIN_THEME_COLOR] = MainThemeColor.DEFAULT.wireName
            prefs[KEY_ACCENT_COLOR] = AccentColor.AMBER.wireName
        }
    }

    private companion object {
        val KEY_PRE_ALARM_ENABLED = booleanPreferencesKey("pre_alarm_notification_enabled")
        val KEY_PRE_ALARM_LEAD_MINUTES = intPreferencesKey("pre_alarm_lead_minutes")
        val KEY_MAIN_THEME_COLOR = stringPreferencesKey("main_theme_color")
        val KEY_ACCENT_COLOR = stringPreferencesKey("accent_color")
        val KEY_TIME_FORMAT = stringPreferencesKey("time_format_preference")
    }
}
