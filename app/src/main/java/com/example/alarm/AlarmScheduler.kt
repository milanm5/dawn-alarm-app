package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.AlarmEntity
import com.example.data.AlarmTimeCalculator

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(alarm: AlarmEntity): Long? {
        if (!alarm.enabled || alarm.id <= 0L) {
            cancel(alarm.id)
            return null
        }
        val manager = alarmManager ?: return null
        val triggerMillis = AlarmTimeCalculator.computeNextTriggerMillis(
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDaysMask = alarm.repeatDaysMask
        )
        scheduleAtMillis(manager, alarm.id, triggerMillis, isSnooze = false)
        return triggerMillis
    }

    fun scheduleSnooze(alarmId: Long, snoozeMinutes: Int): Long? {
        val manager = alarmManager ?: return null
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleAtMillis(manager, alarmId, triggerMillis, isSnooze = true)
        return triggerMillis
    }

    private fun scheduleAtMillis(
        manager: AlarmManager,
        alarmId: Long,
        triggerMillis: Long,
        isSnooze: Boolean
    ) {
        val triggerIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_IS_SNOOZE, isSnooze)
        }
        val requestCode = requestCodeFor(alarmId, isSnooze)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms()) {
                val info = AlarmManager.AlarmClockInfo(triggerMillis, showIntent)
                manager.setAlarmClock(info, pendingIntent)
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }
    }

    fun cancel(alarmId: Long) {
        if (alarmId <= 0L) return
        val manager = alarmManager ?: return
        listOf(false, true).forEach { isSnooze ->
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_TRIGGER_ALARM
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCodeFor(alarmId, isSnooze),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                manager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun rescheduleAll(alarms: List<AlarmEntity>) {
        alarms.forEach { alarm ->
            if (alarm.enabled) schedule(alarm) else cancel(alarm.id)
        }
    }

    private fun requestCodeFor(alarmId: Long, isSnooze: Boolean): Int {
        val base = (alarmId and 0x0FFFFFFFL).toInt()
        return if (isSnooze) base or 0x40000000 else base
    }
}
