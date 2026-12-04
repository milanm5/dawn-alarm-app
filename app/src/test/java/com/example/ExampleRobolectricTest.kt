package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmScheduler
import com.example.data.AlarmEntity
import com.example.data.AlarmRepository
import com.example.data.AlarmSoundOption
import com.example.data.AlarmTimeCalculator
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
    private lateinit var repository: AlarmRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DawnDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AlarmRepository(
            context = context,
            alarmDao = db.alarmDao(),
            customSoundDao = db.customSoundDao(),
            scheduler = AlarmScheduler(context)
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
}
