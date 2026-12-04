package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SoundSource(val wireName: String) {
    BUILTIN("BUILTIN"),
    CUSTOM("CUSTOM"),
    SYSTEM("SYSTEM");

    companion object {
        fun fromWire(value: String): SoundSource =
            entries.firstOrNull { it.wireName == value } ?: BUILTIN
    }
}

enum class DismissChallenge(val wireName: String, val label: String) {
    NONE("NONE", "Standard Tap"),
    MATH("MATH", "Math Puzzle");

    companion object {
        fun fromWire(value: String?): DismissChallenge =
            entries.firstOrNull { it.wireName == value } ?: NONE
    }
}

enum class AlarmIntensity(
    val wireName: String,
    val label: String,
    val description: String
) {
    GENTLE("GENTLE", "Gentle", "Soft volume ramp and light vibration pulses"),
    BALANCED("BALANCED", "Balanced", "Standard alarm volume and steady vibration"),
    STRONG("STRONG", "Strong", "Full-power audio and rapid high-energy vibration");

    companion object {
        fun fromWire(value: String?): AlarmIntensity =
            entries.firstOrNull { it.wireName == value } ?: BALANCED
    }
}

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val tag: String = "",
    val enabled: Boolean = true,
    val repeatDaysMask: Int = 0,
    val soundUri: String,
    val soundTitle: String,
    val soundSource: String = SoundSource.BUILTIN.wireName,
    val vibrate: Boolean = true,
    val gradualVolume: Boolean = true,
    val volumePercent: Int = 85,
    val snoozeMinutes: Int = 10,
    val preAlarmNotification: Boolean = true,
    val deleteAfterRinging: Boolean = false,
    val autoSilenceMinutes: Int = 10,
    val dismissChallenge: String = DismissChallenge.NONE.wireName,
    val intensity: String = AlarmIntensity.BALANCED.wireName,
    val skippedOccurrenceMillis: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_sounds")
data class CustomSoundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val uriString: String,
    val durationMs: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)
