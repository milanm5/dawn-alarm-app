package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.alarm.AlarmScheduler
import kotlinx.coroutines.flow.Flow

class AlarmRepository(
    private val context: Context,
    private val alarmDao: AlarmDao,
    private val customSoundDao: CustomSoundDao,
    private val scheduler: AlarmScheduler,
    private val settingsRepository: AppSettingsRepository
) {
    val alarms: Flow<List<AlarmEntity>> = alarmDao.observeAlarms()
    val customSounds: Flow<List<CustomSoundEntity>> = customSoundDao.observeCustomSounds()

    suspend fun getAlarmById(id: Long): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun upsertAlarm(alarm: AlarmEntity): Long {
        val clean = alarm.copy(skippedOccurrenceMillis = 0L)
        val savedId = if (clean.id == 0L) {
            alarmDao.insertAlarm(clean)
        } else {
            alarmDao.updateAlarm(clean)
            clean.id
        }
        val persisted = clean.copy(id = savedId)
        val settings = settingsRepository.getSettingsOnce()
        if (persisted.enabled) {
            scheduler.schedule(persisted, settings)
        } else {
            scheduler.cancel(savedId)
        }
        return savedId
    }

    suspend fun toggleAlarm(alarmId: Long, enabled: Boolean) {
        val existing = alarmDao.getAlarmById(alarmId) ?: return
        val updated = existing.copy(enabled = enabled, skippedOccurrenceMillis = 0L)
        alarmDao.updateAlarm(updated)
        val settings = settingsRepository.getSettingsOnce()
        if (enabled) scheduler.schedule(updated, settings) else scheduler.cancel(alarmId)
    }

    suspend fun skipAlarmForToday(alarmId: Long, occurrenceMillis: Long? = null): AlarmEntity? {
        val existing = alarmDao.getAlarmById(alarmId) ?: return null
        val now = System.currentTimeMillis()
        val settings = settingsRepository.getSettingsOnce()
        val updated = if (existing.repeatDaysMask == AlarmTimeCalculator.ONCE_MASK) {
            existing.copy(enabled = false, skippedOccurrenceMillis = 0L)
        } else {
            val targetOccurrence = occurrenceMillis?.takeIf { it > now }
                ?: AlarmTimeCalculator.computeNextTriggerMillis(
                    hour = existing.hour,
                    minute = existing.minute,
                    repeatDaysMask = existing.repeatDaysMask,
                    nowMillis = now,
                    skippedOccurrenceMillis = existing.skippedOccurrenceMillis
                )
            existing.copy(skippedOccurrenceMillis = targetOccurrence)
        }
        alarmDao.updateAlarm(updated)
        scheduler.cancelPreAlarmNotification(alarmId)
        if (updated.enabled) {
            scheduler.schedule(updated, settings)
        } else {
            scheduler.cancel(alarmId)
        }
        return updated
    }

    suspend fun resumeSkippedAlarm(alarmId: Long): AlarmEntity? {
        val existing = alarmDao.getAlarmById(alarmId) ?: return null
        val updated = existing.copy(skippedOccurrenceMillis = 0L)
        alarmDao.updateAlarm(updated)
        val settings = settingsRepository.getSettingsOnce()
        if (updated.enabled) {
            scheduler.schedule(updated, settings)
        }
        return updated
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) {
        scheduler.cancel(alarm.id)
        alarmDao.deleteAlarmById(alarm.id)
    }

    suspend fun restoreAlarms(alarms: List<AlarmEntity>) {
        if (alarms.isEmpty()) return
        val restoredIds = alarmDao.insertAlarms(alarms)
        val settings = settingsRepository.getSettingsOnce()
        alarms.zip(restoredIds).forEach { (alarm, id) ->
            val entity = alarm.copy(id = id)
            if (entity.enabled) scheduler.schedule(entity, settings)
        }
    }

    suspend fun bulkSetEnabled(ids: Set<Long>, enabled: Boolean) {
        if (ids.isEmpty()) return
        val idList = ids.toList()
        alarmDao.setEnabledForIds(idList, enabled)
        val updated = alarmDao.getAlarmsByIds(idList)
        val settings = settingsRepository.getSettingsOnce()
        scheduler.rescheduleAll(updated, settings)
    }

    suspend fun bulkShiftTime(ids: Set<Long>, deltaMinutes: Int) {
        if (ids.isEmpty() || deltaMinutes == 0) return
        val existing = alarmDao.getAlarmsByIds(ids.toList())
        val updated = existing.map { alarm ->
            val (newHour, newMinute) = AlarmTimeCalculator.shiftHourMinute(
                alarm.hour,
                alarm.minute,
                deltaMinutes
            )
            alarm.copy(hour = newHour, minute = newMinute, skippedOccurrenceMillis = 0L)
        }
        alarmDao.updateAlarms(updated)
        val settings = settingsRepository.getSettingsOnce()
        scheduler.rescheduleAll(updated, settings)
    }

    suspend fun bulkSetRepeatMask(ids: Set<Long>, mask: Int) {
        if (ids.isEmpty()) return
        val idList = ids.toList()
        alarmDao.setRepeatMaskForIds(idList, mask)
        val updated = alarmDao.getAlarmsByIds(idList)
        val settings = settingsRepository.getSettingsOnce()
        scheduler.rescheduleAll(updated, settings)
    }

    suspend fun bulkSetSound(ids: Set<Long>, sound: AlarmSoundOption) {
        if (ids.isEmpty()) return
        alarmDao.setSoundForIds(
            ids = ids.toList(),
            soundUri = sound.uriString,
            soundTitle = sound.title,
            soundSource = sound.source.wireName
        )
    }

    suspend fun bulkDelete(ids: Set<Long>): List<AlarmEntity> {
        if (ids.isEmpty()) return emptyList()
        val idList = ids.toList()
        val snapshot = alarmDao.getAlarmsByIds(idList)
        idList.forEach { scheduler.cancel(it) }
        alarmDao.deleteAlarmsByIds(idList)
        return snapshot
    }

    suspend fun importCustomAudio(uri: Uri): CustomSoundEntity {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val uriString = uri.toString()
        val existing = customSoundDao.getByUri(uriString)
        if (existing != null) return existing

        val (title, durationMs) = SoundCatalog.extractAudioMetadata(context, uri)
        val entity = CustomSoundEntity(
            title = title,
            uriString = uriString,
            durationMs = durationMs
        )
        val id = customSoundDao.insertCustomSound(entity)
        return entity.copy(id = id)
    }

    suspend fun renameCustomSound(id: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            customSoundDao.updateTitle(id, clean)
        }
    }

    suspend fun deleteCustomSound(sound: CustomSoundEntity) {
        customSoundDao.deleteById(sound.id)
    }

    suspend fun rescheduleAllEnabledAlarms() {
        val all = alarmDao.getAllAlarmsOnce()
        val settings = settingsRepository.getSettingsOnce()
        scheduler.rescheduleAll(all, settings)
    }
}
