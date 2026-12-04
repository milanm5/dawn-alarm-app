package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.DawnApplication
import com.example.data.AlarmTimeCalculator
import com.example.data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TRIGGER_ALARM -> {
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
                if (alarmId <= 0L) return

                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val wakeLock = pm?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "Dawn:AlarmTriggerWakeLock"
                )
                runCatching { wakeLock?.acquire(5_000L) }

                val serviceIntent = Intent(context, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_START_ALARM
                    putExtra(AlarmService.EXTRA_ALARM_ID, alarmId)
                    putExtra(AlarmService.EXTRA_IS_SNOOZE, isSnooze)
                }
                ContextCompat.startForegroundService(context, serviceIntent)
            }

            ACTION_PRE_ALARM -> {
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                val occurrenceMillis = intent.getLongExtra(EXTRA_OCCURRENCE_MILLIS, 0L)
                val leadMinutes = intent.getIntExtra(
                    EXTRA_LEAD_MINUTES,
                    AppSettings.DEFAULT_PRE_ALARM_LEAD_MINUTES
                )
                if (alarmId <= 0L) return

                val pendingResult = goAsync()
                val app = context.applicationContext as DawnApplication
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val settings = app.settingsRepository.getSettingsOnce()
                        if (!settings.preAlarmNotificationEnabled) return@launch
                        val alarm = app.repository.getAlarmById(alarmId) ?: return@launch
                        if (!alarm.enabled ||
                            !alarm.preAlarmNotification ||
                            AlarmTimeCalculator.isCurrentlySkipped(alarm)
                        ) {
                            return@launch
                        }
                        PreAlarmNotificationHelper.showUpcomingNotification(
                            context = context,
                            alarm = alarm,
                            occurrenceMillis = occurrenceMillis,
                            leadMinutes = leadMinutes,
                            isPreview = false,
                            accentColor = settings.accentColor,
                            timeFormatPreference = settings.timeFormatPreference
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_SKIP_FOR_TODAY -> {
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                val occurrenceMillis = intent.getLongExtra(EXTRA_OCCURRENCE_MILLIS, 0L)
                val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (notificationId != -1) {
                    PreAlarmNotificationHelper.cancelById(context, notificationId)
                }
                if (alarmId <= 0L) return

                val pendingResult = goAsync()
                val app = context.applicationContext as DawnApplication
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.repository.skipAlarmForToday(
                            alarmId = alarmId,
                            occurrenceMillis = occurrenceMillis.takeIf { it > 0L }
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_DISMISS_FROM_NOTIFICATION -> {
                val serviceIntent = Intent(context, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_DISMISS
                }
                context.startService(serviceIntent)
            }

            ACTION_SNOOZE_FROM_NOTIFICATION -> {
                val serviceIntent = Intent(context, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_SNOOZE
                }
                context.startService(serviceIntent)
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.alarm.ACTION_TRIGGER_ALARM"
        const val ACTION_PRE_ALARM = "com.example.alarm.ACTION_PRE_ALARM"
        const val ACTION_SKIP_FOR_TODAY = "com.example.alarm.ACTION_SKIP_FOR_TODAY"
        const val ACTION_DISMISS_FROM_NOTIFICATION = "com.example.alarm.ACTION_DISMISS_FROM_NOTIFICATION"
        const val ACTION_SNOOZE_FROM_NOTIFICATION = "com.example.alarm.ACTION_SNOOZE_FROM_NOTIFICATION"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_OCCURRENCE_MILLIS = "extra_occurrence_millis"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
