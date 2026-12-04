package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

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
        const val ACTION_DISMISS_FROM_NOTIFICATION = "com.example.alarm.ACTION_DISMISS_FROM_NOTIFICATION"
        const val ACTION_SNOOZE_FROM_NOTIFICATION = "com.example.alarm.ACTION_SNOOZE_FROM_NOTIFICATION"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }
}
