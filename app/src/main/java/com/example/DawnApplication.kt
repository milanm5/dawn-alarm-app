package com.example

import android.app.Application
import com.example.alarm.AlarmScheduler
import com.example.data.AlarmRepository
import com.example.data.AppSettingsRepository
import com.example.data.DawnDatabase

class DawnApplication : Application() {
    val database: DawnDatabase by lazy { DawnDatabase.getInstance(this) }
    val scheduler: AlarmScheduler by lazy { AlarmScheduler(this) }
    val settingsRepository: AppSettingsRepository by lazy { AppSettingsRepository(this) }
    val repository: AlarmRepository by lazy {
        AlarmRepository(
            context = this,
            alarmDao = database.alarmDao(),
            customSoundDao = database.customSoundDao(),
            scheduler = scheduler,
            settingsRepository = settingsRepository
        )
    }
}
