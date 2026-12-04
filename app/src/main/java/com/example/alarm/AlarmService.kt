package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.DawnApplication
import com.example.R
import com.example.data.AccentColor
import com.example.data.AlarmEntity
import com.example.data.AlarmIntensity
import com.example.data.AlarmTimeCalculator
import com.example.data.DismissChallenge
import com.example.data.SoundCatalog
import com.example.ui.theme.accentNotificationArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var fadeJob: Job? = null
    private var autoSilenceJob: Job? = null
    private var vibrator: Vibrator? = null

    private var activeAlarmId: Long = -1L
    private var activeSnoozeMinutes: Int = 10
    private var activeIsTest: Boolean = false
    private var activeDeleteAfterDismiss: Boolean = false
    private var activeDismissChallenge: DismissChallenge = DismissChallenge.NONE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_ALARM, ACTION_TEST_RING -> {
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
                val isTest = intent.action == ACTION_TEST_RING
                val testLabel = intent.getStringExtra(EXTRA_TEST_LABEL).orEmpty()
                val testSoundUri = intent.getStringExtra(EXTRA_TEST_SOUND_URI)
                val testSoundTitle = intent.getStringExtra(EXTRA_TEST_SOUND_TITLE)
                val testVibrate = intent.getBooleanExtra(EXTRA_TEST_VIBRATE, true)
                val testGradual = intent.getBooleanExtra(EXTRA_TEST_GRADUAL, true)
                val testVolume = intent.getIntExtra(EXTRA_TEST_VOLUME, 85)
                val testSnooze = intent.getIntExtra(EXTRA_TEST_SNOOZE, 10)
                val testAutoSilence = intent.getIntExtra(EXTRA_TEST_AUTO_SILENCE, 10)
                val testChallenge = intent.getStringExtra(EXTRA_TEST_DISMISS_CHALLENGE)
                val testIntensity = intent.getStringExtra(EXTRA_TEST_INTENSITY)

                if (!isTest && alarmId > 0L) {
                    PreAlarmNotificationHelper.cancel(this, alarmId)
                }

                ensureChannel()
                // Post immediate foreground notification to satisfy Android foreground timing guarantees
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(
                        title = if (testLabel.isNotBlank()) testLabel else getString(R.string.app_name),
                        soundTitle = testSoundTitle ?: "Alarm ringing",
                        alarmId = alarmId,
                        snoozeMinutes = testSnooze,
                        isTest = isTest,
                        dismissChallenge = DismissChallenge.fromWire(testChallenge),
                        accentColor = AccentColor.AMBER
                    )
                )

                serviceScope.launch {
                    val app = applicationContext as DawnApplication
                    val alarm: AlarmEntity? = withContext(Dispatchers.IO) {
                        if (alarmId > 0L) app.repository.getAlarmById(alarmId) else null
                    }
                    val settings = runCatching {
                        withContext(Dispatchers.IO) { app.settingsRepository.getSettingsOnce() }
                    }.getOrNull()

                    val resolvedLabel = when {
                        isTest -> testLabel.ifBlank { "Test Alarm" }
                        alarm != null && alarm.label.isNotBlank() -> alarm.label
                        else -> "Alarm"
                    }
                    val resolvedSoundUri = if (isTest && !testSoundUri.isNullOrBlank()) {
                        testSoundUri
                    } else {
                        alarm?.soundUri ?: SoundCatalog.defaultSound(this@AlarmService).uriString
                    }
                    val resolvedSoundTitle = if (isTest && !testSoundTitle.isNullOrBlank()) {
                        testSoundTitle
                    } else {
                        alarm?.soundTitle ?: "Dawn Horizon"
                    }
                    val resolvedVibrate = if (isTest) testVibrate else (alarm?.vibrate ?: true)
                    val resolvedGradual = if (isTest) testGradual else (alarm?.gradualVolume ?: true)
                    val resolvedVolume = if (isTest) testVolume else (alarm?.volumePercent ?: 85)
                    val resolvedSnooze = if (isTest) testSnooze else (alarm?.snoozeMinutes ?: 10)
                    val resolvedAutoSilence = if (isTest) {
                        testAutoSilence
                    } else {
                        alarm?.autoSilenceMinutes ?: 10
                    }
                    val resolvedChallenge = DismissChallenge.fromWire(
                        if (isTest) testChallenge else alarm?.dismissChallenge
                    )
                    val resolvedIntensity = AlarmIntensity.fromWire(
                        if (isTest) testIntensity else alarm?.intensity
                    )

                    activeAlarmId = alarm?.id ?: alarmId
                    activeSnoozeMinutes = resolvedSnooze
                    activeIsTest = isTest
                    activeDismissChallenge = resolvedChallenge
                    activeDeleteAfterDismiss = !isTest &&
                        alarm != null &&
                        alarm.repeatDaysMask == AlarmTimeCalculator.ONCE_MASK &&
                        alarm.deleteAfterRinging

                    if (!isTest && alarm != null) {
                        withContext(Dispatchers.IO) {
                            if (alarm.repeatDaysMask == AlarmTimeCalculator.ONCE_MASK && !isSnooze) {
                                app.repository.toggleAlarm(alarm.id, false)
                            } else {
                                app.scheduler.schedule(alarm)
                            }
                        }
                    }

                    val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    notifManager.notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            title = resolvedLabel,
                            soundTitle = resolvedSoundTitle,
                            alarmId = activeAlarmId,
                            snoozeMinutes = activeSnoozeMinutes,
                            isTest = isTest,
                            dismissChallenge = resolvedChallenge,
                            accentColor = settings?.accentColor ?: AccentColor.AMBER
                        )
                    )

                    launchRingActivity(
                        alarmId = activeAlarmId,
                        label = resolvedLabel,
                        soundTitle = resolvedSoundTitle,
                        snoozeMinutes = activeSnoozeMinutes,
                        isTest = isTest,
                        dismissChallenge = resolvedChallenge
                    )

                    startAudioAndVibration(
                        soundUriString = resolvedSoundUri,
                        vibrate = resolvedVibrate,
                        gradual = resolvedGradual,
                        volumePercent = resolvedVolume,
                        intensity = resolvedIntensity
                    )

                    scheduleAutoSilence(resolvedAutoSilence)
                }
            }

            ACTION_DISMISS -> {
                stopAlarmAndFinish(performAutoDelete = true)
            }

            ACTION_SNOOZE -> {
                val alarmId = activeAlarmId
                val snoozeMins = activeSnoozeMinutes
                val wasTest = activeIsTest
                if (!wasTest && alarmId > 0L) {
                    val app = applicationContext as DawnApplication
                    app.scheduler.scheduleSnooze(alarmId, snoozeMins)
                }
                stopAlarmAndFinish(performAutoDelete = false)
            }
        }
        return START_NOT_STICKY
    }

    private fun scheduleAutoSilence(minutes: Int) {
        autoSilenceJob?.cancel()
        if (minutes <= 0) return
        autoSilenceJob = serviceScope.launch {
            delay(minutes * 60_000L)
            stopAlarmAndFinish(performAutoDelete = true)
        }
    }

    private fun startAudioAndVibration(
        soundUriString: String,
        vibrate: Boolean,
        gradual: Boolean,
        volumePercent: Int,
        intensity: AlarmIntensity
    ) {
        stopAudioAndVibration()
        val baseVolume = (volumePercent.coerceIn(10, 100) / 100f)
        val targetVolume = when (intensity) {
            AlarmIntensity.GENTLE -> (baseVolume * 0.65f).coerceAtLeast(0.15f)
            AlarmIntensity.BALANCED -> baseVolume
            AlarmIntensity.STRONG -> (baseVolume * 1.15f).coerceAtMost(1.0f)
        }
        val shouldFade = gradual || intensity == AlarmIntensity.GENTLE
        val startVolume = if (shouldFade) (targetVolume * 0.12f) else targetVolume
        val fadeStepDelayMs = when (intensity) {
            AlarmIntensity.GENTLE -> 1_200L
            AlarmIntensity.BALANCED -> 800L
            AlarmIntensity.STRONG -> 350L
        }

        val player = MediaPlayer()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        player.setAudioAttributes(attrs)
        player.isLooping = true

        val prepared = runCatching {
            player.setDataSource(this, Uri.parse(soundUriString))
            player.prepare()
            true
        }.getOrElse {
            player.reset()
            runCatching {
                val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: Uri.parse(SoundCatalog.defaultSound(this).uriString)
                player.setAudioAttributes(attrs)
                player.isLooping = true
                player.setDataSource(this, fallback)
                player.prepare()
                true
            }.getOrDefault(false)
        }

        if (prepared) {
            player.setVolume(startVolume, startVolume)
            player.start()
            mediaPlayer = player

            if (shouldFade) {
                fadeJob = serviceScope.launch {
                    val steps = 20
                    for (step in 1..steps) {
                        delay(fadeStepDelayMs)
                        val frac = step.toFloat() / steps.toFloat()
                        val v = startVolume + (targetVolume - startVolume) * frac
                        runCatching { mediaPlayer?.setVolume(v, v) }
                    }
                }
            }
        } else {
            runCatching { player.release() }
        }

        if (vibrate) {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator = vib
            if (vib != null && vib.hasVibrator()) {
                val (pattern, amplitudes) = when (intensity) {
                    AlarmIntensity.GENTLE -> longArrayOf(0L, 250L, 900L, 250L, 1200L) to
                        intArrayOf(0, 90, 0, 90, 0)
                    AlarmIntensity.BALANCED -> longArrayOf(0L, 500L, 500L, 500L, 800L) to
                        intArrayOf(0, 175, 0, 175, 0)
                    AlarmIntensity.STRONG -> longArrayOf(0L, 800L, 250L, 800L, 250L, 800L, 400L) to
                        intArrayOf(0, 255, 0, 255, 0, 255, 0)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = if (vib.hasAmplitudeControl()) {
                        VibrationEffect.createWaveform(pattern, amplitudes, 0)
                    } else {
                        VibrationEffect.createWaveform(pattern, 0)
                    }
                    vib.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(pattern, 0)
                }
            }
        }
    }

    private fun stopAudioAndVibration() {
        fadeJob?.cancel()
        fadeJob = null
        autoSilenceJob?.cancel()
        autoSilenceJob = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopAlarmAndFinish(performAutoDelete: Boolean) {
        stopAudioAndVibration()
        sendBroadcast(Intent(ACTION_FINISH_RING_UI).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)

        val shouldDelete = performAutoDelete && activeDeleteAfterDismiss && activeAlarmId > 0L
        if (shouldDelete) {
            val alarmIdToDelete = activeAlarmId
            activeDeleteAfterDismiss = false
            serviceScope.launch {
                withContext(Dispatchers.IO) {
                    val app = applicationContext as DawnApplication
                    app.repository.getAlarmById(alarmIdToDelete)?.let { existing ->
                        app.repository.deleteAlarm(existing)
                    }
                }
                stopSelf()
            }
        } else {
            stopSelf()
        }
    }

    private fun launchRingActivity(
        alarmId: Long,
        label: String,
        soundTitle: String,
        snoozeMinutes: Int,
        isTest: Boolean,
        dismissChallenge: DismissChallenge
    ) {
        val intent = Intent(this, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_TEST_LABEL, label)
            putExtra(EXTRA_TEST_SOUND_TITLE, soundTitle)
            putExtra(EXTRA_TEST_SNOOZE, snoozeMinutes)
            putExtra(EXTRA_IS_TEST, isTest)
            putExtra(EXTRA_TEST_DISMISS_CHALLENGE, dismissChallenge.wireName)
        }
        runCatching { startActivity(intent) }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = getString(R.string.notification_channel_desc)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(
        title: String,
        soundTitle: String,
        alarmId: Long,
        snoozeMinutes: Int,
        isTest: Boolean,
        dismissChallenge: DismissChallenge,
        accentColor: AccentColor
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_TEST_LABEL, title)
            putExtra(EXTRA_TEST_SOUND_TITLE, soundTitle)
            putExtra(EXTRA_TEST_SNOOZE, snoozeMinutes)
            putExtra(EXTRA_IS_TEST, isTest)
            putExtra(EXTRA_TEST_DISMISS_CHALLENGE, dismissChallenge.wireName)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            901,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = if (dismissChallenge == DismissChallenge.MATH) {
            fullScreenPi
        } else {
            PendingIntent.getBroadcast(
                this,
                902,
                Intent(this, AlarmReceiver::class.java).apply {
                    action = AlarmReceiver.ACTION_DISMISS_FROM_NOTIFICATION
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val snoozePi = PendingIntent.getBroadcast(
            this,
            903,
            Intent(this, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SNOOZE_FROM_NOTIFICATION
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setColor(accentNotificationArgb(accentColor))
            .setContentTitle(title)
            .setContentText("Ringing • $soundTitle")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, getString(R.string.action_snooze), snoozePi)
            .addAction(0, getString(R.string.action_dismiss), dismissPi)
            .build()
    }

    override fun onDestroy() {
        stopAudioAndVibration()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "dawn_alarm_channel"
        const val NOTIFICATION_ID = 4201

        const val ACTION_START_ALARM = "com.example.alarm.START_ALARM"
        const val ACTION_TEST_RING = "com.example.alarm.TEST_RING"
        const val ACTION_DISMISS = "com.example.alarm.DISMISS"
        const val ACTION_SNOOZE = "com.example.alarm.SNOOZE"
        const val ACTION_FINISH_RING_UI = "com.example.alarm.FINISH_RING_UI"

        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_TEST_LABEL = "extra_test_label"
        const val EXTRA_TEST_SOUND_URI = "extra_test_sound_uri"
        const val EXTRA_TEST_SOUND_TITLE = "extra_test_sound_title"
        const val EXTRA_TEST_VIBRATE = "extra_test_vibrate"
        const val EXTRA_TEST_GRADUAL = "extra_test_gradual"
        const val EXTRA_TEST_VOLUME = "extra_test_volume"
        const val EXTRA_TEST_SNOOZE = "extra_test_snooze"
        const val EXTRA_TEST_AUTO_SILENCE = "extra_test_auto_silence"
        const val EXTRA_TEST_DISMISS_CHALLENGE = "extra_test_dismiss_challenge"
        const val EXTRA_TEST_INTENSITY = "extra_test_intensity"
    }
}
