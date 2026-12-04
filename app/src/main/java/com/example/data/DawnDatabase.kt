package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [AlarmEntity::class, CustomSoundEntity::class],
    version = 2,
    exportSchema = false
)
abstract class DawnDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun customSoundDao(): CustomSoundDao

    companion object {
        @Volatile
        private var INSTANCE: DawnDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE alarms ADD COLUMN skippedOccurrenceMillis INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): DawnDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                INSTANCE ?: Room.databaseBuilder(
                    appContext,
                    DawnDatabase::class.java,
                    "dawn_alarms.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(SeedCallback(appContext))
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }

    private class SeedCallback(private val appContext: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val dao = getInstance(appContext).alarmDao()
                val base = "android.resource://${appContext.packageName}/"
                dao.insertAlarms(
                    listOf(
                        AlarmEntity(
                            hour = 7,
                            minute = 0,
                            label = "Morning Wakeup",
                            enabled = true,
                            repeatDaysMask = AlarmTimeCalculator.WEEKDAYS_MASK,
                            soundUri = "$base${R.raw.tone_dawn_horizon}",
                            soundTitle = "Dawn Horizon",
                            soundSource = SoundSource.BUILTIN.wireName,
                            vibrate = true,
                            gradualVolume = true,
                            volumePercent = 85,
                            snoozeMinutes = 10
                        ),
                        AlarmEntity(
                            hour = 7,
                            minute = 30,
                            label = "Backup Ring",
                            enabled = false,
                            repeatDaysMask = AlarmTimeCalculator.WEEKDAYS_MASK,
                            soundUri = "$base${R.raw.tone_crisp_bell}",
                            soundTitle = "Crisp Bell",
                            soundSource = SoundSource.BUILTIN.wireName,
                            vibrate = true,
                            gradualVolume = false,
                            volumePercent = 95,
                            snoozeMinutes = 5
                        ),
                        AlarmEntity(
                            hour = 9,
                            minute = 0,
                            label = "Weekend Slow Start",
                            enabled = false,
                            repeatDaysMask = AlarmTimeCalculator.WEEKENDS_MASK,
                            soundUri = "$base${R.raw.tone_soft_chimes}",
                            soundTitle = "Soft Chimes",
                            soundSource = SoundSource.BUILTIN.wireName,
                            vibrate = false,
                            gradualVolume = true,
                            volumePercent = 75,
                            snoozeMinutes = 15
                        )
                    )
                )
            }
        }
    }
}
