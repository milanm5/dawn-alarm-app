package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmScheduler
import com.example.data.AlarmEntity
import com.example.data.AlarmRepository
import com.example.data.AlarmSoundOption
import com.example.data.AlarmTimeCalculator
import com.example.data.AppSettingsRepository
import com.example.data.DawnDatabase
import com.example.data.SoundSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: DawnDatabase
    private lateinit var settingsRepository: AppSettingsRepository
    private lateinit var repository: AlarmRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DawnDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepository = AppSettingsRepository(context)
        repository = AlarmRepository(
            context = context,
            alarmDao = db.alarmDao(),
            customSoundDao = db.customSoundDao(),
            scheduler = AlarmScheduler(context),
            settingsRepository = settingsRepository
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun appName_isDawn() {
        assertEquals("Dawn", context.getString(R.string.app_name))
    }

    @Test
    fun bulkOperations_updateAlarmsCorrectly() = runTest {
        val id1 = repository.upsertAlarm(
            AlarmEntity(
                hour = 6,
                minute = 45,
                label = "Early",
                enabled = true,
                repeatDaysMask = AlarmTimeCalculator.WEEKDAYS_MASK,
                soundUri = "android.resource://${context.packageName}/${R.raw.tone_dawn_horizon}",
                soundTitle = "Dawn Horizon"
            )
        )
        val id2 = repository.upsertAlarm(
            AlarmEntity(
                hour = 23,
                minute = 50,
                label = "Late",
                enabled = false,
                repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
                soundUri = "android.resource://${context.packageName}/${R.raw.tone_crisp_bell}",
                soundTitle = "Crisp Bell"
            )
        )

        val ids = setOf(id1, id2)

        // Bulk shift by +30m
        repository.bulkShiftTime(ids, 30)
        val afterShift = repository.alarms.first().associateBy { it.id }
        assertEquals(7, afterShift[id1]?.hour)
        assertEquals(15, afterShift[id1]?.minute)
        assertEquals(0, afterShift[id2]?.hour)
        assertEquals(20, afterShift[id2]?.minute)

        // Bulk enable
        repository.bulkSetEnabled(ids, true)
        assertTrue(repository.alarms.first().all { it.enabled })

        // Bulk set custom sound
        repository.bulkSetSound(
            ids,
            AlarmSoundOption(
                uriString = "content://custom/track.mp3",
                title = "Favorite Track",
                source = SoundSource.CUSTOM
            )
        )
        assertTrue(repository.alarms.first().all { it.soundTitle == "Favorite Track" })

        // Bulk delete & undo restore
        val snapshot = repository.bulkDelete(ids)
        assertEquals(2, snapshot.size)
        assertTrue(repository.alarms.first().isEmpty())

        repository.restoreAlarms(snapshot)
        assertEquals(2, repository.alarms.first().size)

        // Bulk disable
        repository.bulkSetEnabled(ids, false)
        assertFalse(repository.alarms.first().any { it.enabled })
    }

    @Test
    fun skipAlarmForToday_skipsRepeatingAndDisablesOneTime() = runTest {
        val repeatingId = repository.upsertAlarm(
            AlarmEntity(
                hour = 7,
                minute = 0,
                label = "Daily",
                enabled = true,
                repeatDaysMask = AlarmTimeCalculator.EVERY_DAY_MASK,
                soundUri = "android.resource://${context.packageName}/${R.raw.tone_dawn_horizon}",
                soundTitle = "Dawn Horizon"
            )
        )
        val oneTimeId = repository.upsertAlarm(
            AlarmEntity(
                hour = 8,
                minute = 0,
                label = "Once",
                enabled = true,
                repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
                soundUri = "android.resource://${context.packageName}/${R.raw.tone_crisp_bell}",
                soundTitle = "Crisp Bell"
            )
        )

        val skippedRepeating = repository.skipAlarmForToday(repeatingId)!!
        assertTrue(skippedRepeating.enabled)
        assertTrue(AlarmTimeCalculator.isCurrentlySkipped(skippedRepeating))

        val resumedRepeating = repository.resumeSkippedAlarm(repeatingId)!!
        assertFalse(AlarmTimeCalculator.isCurrentlySkipped(resumedRepeating))

        val skippedOneTime = repository.skipAlarmForToday(oneTimeId)!!
        assertFalse(skippedOneTime.enabled)
    }

    @Test
    fun settingsRepository_persistsPreAlarmPreferences() = runTest {
        val initial = settingsRepository.getSettingsOnce()
        assertTrue(initial.preAlarmNotificationEnabled)
        assertEquals(30, initial.preAlarmLeadMinutes)

        settingsRepository.setPreAlarmLeadMinutes(45)
        settingsRepository.setPreAlarmNotificationEnabled(false)

        val updated = settingsRepository.getSettingsOnce()
        assertFalse(updated.preAlarmNotificationEnabled)
        assertEquals(45, updated.preAlarmLeadMinutes)
        settingsRepository.setPreAlarmLeadMinutes(30)
        settingsRepository.setPreAlarmNotificationEnabled(true)
    }

    @Test
    fun schedulingAlarmWithinLeadWindow_postsPreAlarmNotificationImmediately() = runTest {
        settingsRepository.setPreAlarmLeadMinutes(30)
        settingsRepository.setPreAlarmNotificationEnabled(true)
        org.robolectric.Shadows.shadowOf(context as android.app.Application)
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val cal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.MINUTE, 15)
        }
        val alarmId = repository.upsertAlarm(
            AlarmEntity(
                hour = cal.get(java.util.Calendar.HOUR_OF_DAY),
                minute = cal.get(java.util.Calendar.MINUTE),
                label = "Quick Reminder",
                enabled = true,
                repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
                soundUri = "android.resource://${context.packageName}/${R.raw.tone_dawn_horizon}",
                soundTitle = "Dawn Horizon"
            )
        )
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)
        assertTrue(shadowNm.allNotifications.isNotEmpty())

        // Disabling or cancelling should clear the pre-alarm notification
        repository.toggleAlarm(alarmId, false)
        assertTrue(shadowNm.allNotifications.isEmpty())
    }

    @Test
    fun settingsRepository_persistsThemeAndAccentPreferences() = runTest {
        val initial = settingsRepository.getSettingsOnce()
        assertEquals(com.example.data.MainThemeColor.DEFAULT, initial.mainThemeColor)
        assertEquals(com.example.data.AccentColor.AMBER, initial.accentColor)

        settingsRepository.setMainThemeColor(com.example.data.MainThemeColor.MIDNIGHT)
        settingsRepository.setAccentColor(com.example.data.AccentColor.TEAL)

        val updated = settingsRepository.getSettingsOnce()
        assertEquals(com.example.data.MainThemeColor.MIDNIGHT, updated.mainThemeColor)
        assertEquals(com.example.data.AccentColor.TEAL, updated.accentColor)

        settingsRepository.resetThemeDefaults()
        val reset = settingsRepository.getSettingsOnce()
        assertEquals(com.example.data.MainThemeColor.DEFAULT, reset.mainThemeColor)
        assertEquals(com.example.data.AccentColor.AMBER, reset.accentColor)
    }

    @Test
    fun appIconManager_syncLauncherIconUpdatesComponentEnabledSetting() {
        val pm = context.packageManager
        com.example.ui.theme.AppIconManager.syncLauncherIcon(
            context = context,
            mainThemeColor = com.example.data.MainThemeColor.MIDNIGHT,
            accentColor = com.example.data.AccentColor.TEAL
        )
        val midnightTeal = android.content.ComponentName(
            context.packageName,
            "com.example.LauncherMidnightTeal"
        )
        val defaultAlias = android.content.ComponentName(
            context.packageName,
            com.example.ui.theme.AppIconManager.DEFAULT_ALIAS
        )
        assertEquals(
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            pm.getComponentEnabledSetting(midnightTeal)
        )
        assertEquals(
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            pm.getComponentEnabledSetting(defaultAlias)
        )

        // Restore default icon
        com.example.ui.theme.AppIconManager.syncLauncherIcon(
            context = context,
            mainThemeColor = com.example.data.MainThemeColor.DEFAULT,
            accentColor = com.example.data.AccentColor.AMBER
        )
        assertEquals(
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            pm.getComponentEnabledSetting(defaultAlias)
        )
        assertEquals(
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            pm.getComponentEnabledSetting(midnightTeal)
        )
    }

    @Test
    fun alarmOptions_persistAndSuppressPerAlarmNotification() = runTest {
        settingsRepository.setPreAlarmLeadMinutes(30)
        settingsRepository.setPreAlarmNotificationEnabled(true)
        org.robolectric.Shadows.shadowOf(context as android.app.Application)
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val cal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.MINUTE, 10)
        }
        val alarmId = repository.upsertAlarm(
            AlarmEntity(
                hour = cal.get(java.util.Calendar.HOUR_OF_DAY),
                minute = cal.get(java.util.Calendar.MINUTE),
                label = "Nap",
                tag = "Routine",
                enabled = true,
                repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
                soundUri = "android.resource://${context.packageName}/${R.raw.tone_dawn_horizon}",
                soundTitle = "Dawn Horizon",
                preAlarmNotification = false,
                deleteAfterRinging = true,
                autoSilenceMinutes = 5,
                dismissChallenge = com.example.data.DismissChallenge.MATH.wireName,
                intensity = com.example.data.AlarmIntensity.STRONG.wireName
            )
        )

        val loaded = repository.getAlarmById(alarmId)!!
        assertEquals("Routine", loaded.tag)
        assertFalse(loaded.preAlarmNotification)
        assertTrue(loaded.deleteAfterRinging)
        assertEquals(5, loaded.autoSilenceMinutes)
        assertEquals(com.example.data.DismissChallenge.MATH.wireName, loaded.dismissChallenge)
        assertEquals(com.example.data.AlarmIntensity.STRONG.wireName, loaded.intensity)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)
        assertTrue(shadowNm.allNotifications.isEmpty())
    }

    @Test
    fun settingsRepository_persistsTimeFormatPreference() = runTest {
        val initial = settingsRepository.getSettingsOnce()
        assertEquals(com.example.data.TimeFormatPreference.SYSTEM, initial.timeFormatPreference)

        settingsRepository.setTimeFormatPreference(com.example.data.TimeFormatPreference.HOUR_24)
        assertEquals(
            com.example.data.TimeFormatPreference.HOUR_24,
            settingsRepository.getSettingsOnce().timeFormatPreference
        )

        settingsRepository.setTimeFormatPreference(com.example.data.TimeFormatPreference.HOUR_12)
        assertEquals(
            com.example.data.TimeFormatPreference.HOUR_12,
            settingsRepository.getSettingsOnce().timeFormatPreference
        )

        settingsRepository.setTimeFormatPreference(com.example.data.TimeFormatPreference.SYSTEM)
        assertEquals(
            com.example.data.TimeFormatPreference.SYSTEM,
            settingsRepository.getSettingsOnce().timeFormatPreference
        )
    }
}
