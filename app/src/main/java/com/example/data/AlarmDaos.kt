package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    fun observeAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAllAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun getAlarmById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms WHERE id IN (:ids)")
    suspend fun getAlarmsByIds(ids: List<Long>): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarms(alarms: List<AlarmEntity>): List<Long>

    @Update
    suspend fun updateAlarm(alarm: AlarmEntity)

    @Update
    suspend fun updateAlarms(alarms: List<AlarmEntity>)

    @Query("UPDATE alarms SET enabled = :enabled, skippedOccurrenceMillis = 0 WHERE id IN (:ids)")
    suspend fun setEnabledForIds(ids: List<Long>, enabled: Boolean)

    @Query("UPDATE alarms SET repeatDaysMask = :mask, skippedOccurrenceMillis = 0 WHERE id IN (:ids)")
    suspend fun setRepeatMaskForIds(ids: List<Long>, mask: Int)

    @Query("UPDATE alarms SET soundUri = :soundUri, soundTitle = :soundTitle, soundSource = :soundSource WHERE id IN (:ids)")
    suspend fun setSoundForIds(
        ids: List<Long>,
        soundUri: String,
        soundTitle: String,
        soundSource: String
    )

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Long)

    @Query("DELETE FROM alarms WHERE id IN (:ids)")
    suspend fun deleteAlarmsByIds(ids: List<Long>)
}

@Dao
interface CustomSoundDao {
    @Query("SELECT * FROM custom_sounds ORDER BY addedAt DESC")
    fun observeCustomSounds(): Flow<List<CustomSoundEntity>>

    @Query("SELECT * FROM custom_sounds WHERE uriString = :uriString LIMIT 1")
    suspend fun getByUri(uriString: String): CustomSoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomSound(sound: CustomSoundEntity): Long

    @Query("UPDATE custom_sounds SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("DELETE FROM custom_sounds WHERE id = :id")
    suspend fun deleteById(id: Long)
}
