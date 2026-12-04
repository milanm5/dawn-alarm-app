package com.example.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AccentColor
import com.example.data.AlarmEntity
import com.example.data.AlarmTimeCalculator
import com.example.data.TimeFormatPreference
import com.example.ui.theme.accentNotificationArgb

object PreAlarmNotificationHelper {

    const val CHANNEL_ID = "dawn_upcoming_alarm_channel"
    private const val NOTIFICATION_ID_BASE = 6200
    const val PREVIEW_NOTIFICATION_ID = 6199

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_upcoming_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.notification_upcoming_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showUpcomingNotification(
        context: Context,
        alarm: AlarmEntity,
        occurrenceMillis: Long,
        leadMinutes: Int,
        isPreview: Boolean = false,
        accentColor: AccentColor = AccentColor.AMBER,
        timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureChannel(context)

        val is24Hour = timeFormatPreference.resolveIs24Hour(context)
        val formatted = AlarmTimeCalculator.formatTime(alarm.hour, alarm.minute, is24Hour)
        val timeText = listOfNotNull(formatted.mainText, formatted.period).joinToString(" ")
        val label = alarm.label.ifBlank { "Alarm" }
        val notificationId = if (isPreview && alarm.id <= 0L) {
            PREVIEW_NOTIFICATION_ID
        } else {
            notificationIdFor(alarm.id)
        }

        val openAppPi = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val skipIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SKIP_FOR_TODAY
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarm.id)
            putExtra(AlarmReceiver.EXTRA_OCCURRENCE_MILLIS, occurrenceMillis)
            putExtra(AlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val skipPi = PendingIntent.getBroadcast(
            context,
            notificationId + 50_000,
            skipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.pre_alarm_notif_title, timeText)
        val bodyPrefix = if (isPreview) "Preview • " else ""
        val body = "${bodyPrefix}${context.getString(R.string.pre_alarm_notif_body, label, leadMinutes)}"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setColor(accentNotificationArgb(accentColor))
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openAppPi)
            .addAction(
                0,
                context.getString(R.string.action_turn_off_today),
                skipPi
            )
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
        return true
    }

    fun cancel(context: Context, alarmId: Long) {
        if (alarmId <= 0L) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(notificationIdFor(alarmId))
    }

    fun cancelById(context: Context, notificationId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(notificationId)
    }

    private fun notificationIdFor(alarmId: Long): Int =
        NOTIFICATION_ID_BASE + (alarmId and 0x0FFFFFFFL).toInt()
}
