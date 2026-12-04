package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.alarm.AlarmScheduler
import com.example.data.AccentColor
import com.example.data.AlarmRepository
import com.example.data.AppSettingsRepository
import com.example.data.DawnDatabase
import com.example.data.MainThemeColor
import com.example.ui.theme.AppIconManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var startedActivityCount = 0
    private var pendingIconSync = false
    private var pendingMainTheme = MainThemeColor.DEFAULT
    private var pendingAccent = AccentColor.AMBER

    override fun onCreate() {
        super.onCreate()

        appScope.launch {
            val settings = runCatching { settingsRepository.getSettingsOnce() }.getOrNull()
            if (settings != null && !AppIconManager.isSynced(
                    this@DawnApplication,
                    settings.mainThemeColor,
                    settings.accentColor
                )
            ) {
                markLauncherIconPending(settings.mainThemeColor, settings.accentColor)
            }
        }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
            }

            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0 && !activity.isChangingConfigurations && pendingIconSync) {
                    pendingIconSync = false
                    AppIconManager.syncLauncherIcon(
                        context = this@DawnApplication,
                        mainThemeColor = pendingMainTheme,
                        accentColor = pendingAccent
                    )
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    fun markLauncherIconPending(mainThemeColor: MainThemeColor, accentColor: AccentColor) {
        pendingMainTheme = mainThemeColor
        pendingAccent = accentColor
        pendingIconSync = !AppIconManager.isSynced(this, mainThemeColor, accentColor)
    }
}
