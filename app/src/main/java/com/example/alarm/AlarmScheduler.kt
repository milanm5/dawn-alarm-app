package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.AlarmEntity
import com.example.data.AlarmTimeCalculator
import com.example.data.AppSettings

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

    fun schedule(alarm: AlarmEntity, settings: AppSettings = AppSettings()): Long? {
        if (!alarm.enabled || alarm.id <= 0L) {
            cancel(alarm.id)
            return null
        }
        val manager = alarmManager ?: return null
        val triggerMillis = AlarmTimeCalculator.computeNextTriggerMillis(
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDaysMask = alarm.repeatDaysMask,
            skippedOccurrenceMillis = alarm.skippedOccurrenceMillis
        )
        scheduleAtMillis(manager, alarm.id, triggerMillis, isSnooze = false)
        schedulePreAlarm(manager, alarm, triggerMillis, settings)
        return triggerMillis
    }

    fun scheduleSnooze(alarmId: Long, snoozeMinutes: Int): Long? {
        val manager = alarmManager ?: return null
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleAtMillis(manager, alarmId, triggerMillis, isSnooze = true)
        return triggerMillis
    }

    private fun schedulePreAlarm(
        manager: AlarmManager,
        alarm: AlarmEntity,
        occurrenceMillis: Long,
        settings: AppSettings
    ) {
        cancelPreAlarmBroadcast(manager, alarm.id)
        if (!settings.preAlarmNotificationEnabled || !alarm.preAlarmNotification) {
            PreAlarmNotificationHelper.cancel(context, alarm.id)
            return
        }
        val leadMinutes = settings.preAlarmLeadMinutes.coerceIn(
            AppSettings.MIN_PRE_ALARM_LEAD_MINUTES,
            AppSettings.MAX_PRE_ALARM_LEAD_MINUTES
        )
        val nowMillis = System.currentTimeMillis()
        val preTriggerMillis = occurrenceMillis - leadMinutes * 60_000L
        if (preTriggerMillis <= nowMillis) {
            // Alarm is already within the lead window (e.g., set for 15m with 30m lead time)
            if (occurrenceMillis > nowMillis) {
                val remainingMinutes = ((occurrenceMillis - nowMillis + 59_999L) / 60_000L)
                    .toInt()
                    .coerceAtLeast(1)
                PreAlarmNotificationHelper.showUpcomingNotification(
                    context = context,
                    alarm = alarm,
                    occurrenceMillis = occurrenceMillis,
                    leadMinutes = remainingMinutes,
                    isPreview = false,
                    accentColor = settings.accentColor,
                    timeFormatPreference = settings.timeFormatPreference
                )
            }
            return
        }

        // Moved outside the lead window; clear any earlier notification for this alarm
        PreAlarmNotificationHelper.cancel(context, alarm.id)

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_PRE_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarm.id)
            putExtra(AlarmReceiver.EXTRA_OCCURRENCE_MILLIS, occurrenceMillis)
            putExtra(AlarmReceiver.EXTRA_LEAD_MINUTES, leadMinutes)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            preAlarmRequestCodeFor(alarm.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    preTriggerMillis,
                    pi
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    preTriggerMillis,
                    pi
                )
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                preTriggerMillis,
                pi
            )
        }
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
        cancelPreAlarmBroadcast(manager, alarmId)
        PreAlarmNotificationHelper.cancel(context, alarmId)
    }

    fun cancelPreAlarmNotification(alarmId: Long) {
        PreAlarmNotificationHelper.cancel(context, alarmId)
    }

    private fun cancelPreAlarmBroadcast(manager: AlarmManager, alarmId: Long) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_PRE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            preAlarmRequestCodeFor(alarmId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            manager.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleAll(alarms: List<AlarmEntity>, settings: AppSettings = AppSettings()) {
        alarms.forEach { alarm ->
            if (alarm.enabled) schedule(alarm, settings) else cancel(alarm.id)
        }
    }

    private fun requestCodeFor(alarmId: Long, isSnooze: Boolean): Int {
        val base = (alarmId and 0x0FFFFFFFL).toInt()
        return if (isSnooze) base or 0x40000000 else base
    }

    private fun preAlarmRequestCodeFor(alarmId: Long): Int {
        val base = (alarmId and 0x0FFFFFFFL).toInt()
        return base or 0x20000000
    }
}
