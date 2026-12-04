package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DawnApplication
import com.example.alarm.AlarmService
import com.example.alarm.PreAlarmNotificationHelper
import com.example.alarm.SoundPreviewPlayer
import com.example.data.AccentColor
import com.example.data.AlarmEntity
import com.example.data.AlarmIntensity
import com.example.data.AlarmSoundOption
import com.example.data.AlarmTimeCalculator
import com.example.data.AppSettings
import com.example.data.CustomSoundEntity
import com.example.data.DismissChallenge
import com.example.data.MainThemeColor
import com.example.data.SoundCatalog
import com.example.data.SoundSource
import com.example.data.TimeFormatPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class AlarmDraft(
    val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val label: String,
    val tag: String,
    val enabled: Boolean,
    val repeatDaysMask: Int,
    val soundUri: String,
    val soundTitle: String,
    val soundSource: SoundSource,
    val vibrate: Boolean,
    val gradualVolume: Boolean,
    val volumePercent: Int,
    val snoozeMinutes: Int,
    val preAlarmNotification: Boolean,
    val deleteAfterRinging: Boolean,
    val autoSilenceMinutes: Int,
    val dismissChallenge: DismissChallenge,
    val intensity: AlarmIntensity
)

enum class BulkSheetType {
    SHIFT_TIME,
    REPEAT_DAYS,
    DELETE_CONFIRM
}

sealed interface SoundPickerTarget {
    data object SingleDraft : SoundPickerTarget
    data class BulkSelection(val ids: Set<Long>) : SoundPickerTarget
    data object LibraryBrowse : SoundPickerTarget
}

data class NextAlarmSummary(
    val alarm: AlarmEntity,
    val triggerMillis: Long,
    val countdownText: String
)

data class AlarmUiState(
    val alarms: List<AlarmEntity> = emptyList(),
    val builtInSounds: List<AlarmSoundOption> = emptyList(),
    val customSounds: List<CustomSoundEntity> = emptyList(),
    val systemSounds: List<AlarmSoundOption> = emptyList(),
    val isBulkEditMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val nextAlarm: NextAlarmSummary? = null,
    val editorDraft: AlarmDraft? = null,
    val soundPickerTarget: SoundPickerTarget? = null,
    val bulkSheetType: BulkSheetType? = null,
    val playingPreviewUri: String? = null,
    val canScheduleExactAlarms: Boolean = true,
    val appSettings: AppSettings = AppSettings(),
    val showSettings: Boolean = false,
    val existingTags: List<String> = emptyList()
)

sealed interface UiMessage {
    data class Info(val text: String) : UiMessage
    data class UndoBulkDelete(val text: String, val deletedAlarms: List<AlarmEntity>) : UiMessage
}

class AlarmViewModel(application: Application) : AndroidViewModel(application) {

    private val dawnApp = application as DawnApplication
    private val repository = dawnApp.repository
    private val settingsRepository = dawnApp.settingsRepository
    private val scheduler = dawnApp.scheduler
    private val previewPlayer = SoundPreviewPlayer(application)

    private val builtInSounds = SoundCatalog.getBuiltInSounds(application)
    private val systemSoundsFlow = MutableStateFlow<List<AlarmSoundOption>>(emptyList())
    private val isBulkModeFlow = MutableStateFlow(false)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val editorDraftFlow = MutableStateFlow<AlarmDraft?>(null)
    private val soundPickerTargetFlow = MutableStateFlow<SoundPickerTarget?>(null)
    private val bulkSheetTypeFlow = MutableStateFlow<BulkSheetType?>(null)
    private val exactAlarmAllowedFlow = MutableStateFlow(scheduler.canScheduleExactAlarms())
    private val clockTickFlow = MutableStateFlow(System.currentTimeMillis())
    private val showSettingsFlow = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<UiMessage>()
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<AlarmUiState> = combine(
        repository.alarms,
        repository.customSounds,
        systemSoundsFlow,
        isBulkModeFlow,
        selectedIdsFlow,
        editorDraftFlow,
        soundPickerTargetFlow,
        bulkSheetTypeFlow,
        previewPlayer.playingUri,
        exactAlarmAllowedFlow,
        clockTickFlow,
        settingsRepository.settingsFlow,
        showSettingsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val alarms = values[0] as List<AlarmEntity>
        @Suppress("UNCHECKED_CAST")
        val customSounds = values[1] as List<CustomSoundEntity>
        @Suppress("UNCHECKED_CAST")
        val systemSounds = values[2] as List<AlarmSoundOption>
        val isBulk = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val rawSelected = values[4] as Set<Long>
        val draft = values[5] as AlarmDraft?
        val soundTarget = values[6] as SoundPickerTarget?
        val bulkSheet = values[7] as BulkSheetType?
        val playingUri = values[8] as String?
        val exactAllowed = values[9] as Boolean
        val nowMillis = values[10] as Long
        val appSettings = values[11] as AppSettings
        val showSettings = values[12] as Boolean

        val validIds = alarms.map { it.id }.toSet()
        val cleanedSelected = rawSelected.intersect(validIds)

        val nextAlarm = alarms
            .filter { it.enabled }
            .map { alarm ->
                val trigger = AlarmTimeCalculator.computeNextTriggerMillis(
                    hour = alarm.hour,
                    minute = alarm.minute,
                    repeatDaysMask = alarm.repeatDaysMask,
                    nowMillis = nowMillis,
                    skippedOccurrenceMillis = alarm.skippedOccurrenceMillis
                )
                Triple(alarm, trigger, AlarmTimeCalculator.formatCountdown(trigger, nowMillis))
            }
            .minByOrNull { it.second }
            ?.let { (alarm, trigger, countdown) ->
                NextAlarmSummary(alarm, trigger, countdown)
            }

        val existingTags = AlarmTimeCalculator.extractDistinctTags(alarms)

        AlarmUiState(
            alarms = alarms,
            builtInSounds = builtInSounds,
            customSounds = customSounds,
            systemSounds = systemSounds,
            isBulkEditMode = isBulk,
            selectedIds = cleanedSelected,
            nextAlarm = nextAlarm,
            editorDraft = draft,
            soundPickerTarget = soundTarget,
            bulkSheetType = bulkSheet,
            playingPreviewUri = playingUri,
            canScheduleExactAlarms = exactAllowed,
            appSettings = appSettings,
            showSettings = showSettings,
            existingTags = existingTags
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlarmUiState(builtInSounds = builtInSounds)
    )

    init {
        viewModelScope.launch {
            systemSoundsFlow.value = SoundCatalog.loadSystemAlarmSounds(getApplication())
        }
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                clockTickFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun refreshPermissions() {
        exactAlarmAllowedFlow.value = scheduler.canScheduleExactAlarms()
    }

    fun rescheduleAll() {
        viewModelScope.launch {
            repository.rescheduleAllEnabledAlarms()
        }
    }

    fun toggleAlarmEnabled(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAlarm(alarm.id, enabled)
            clockTickFlow.value = System.currentTimeMillis()
        }
    }

    fun resumeSkippedAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            repository.resumeSkippedAlarm(alarm.id)
            clockTickFlow.value = System.currentTimeMillis()
            val label = alarm.label.ifBlank { "Alarm" }
            _messages.emit(UiMessage.Info("Resumed $label for today"))
        }
    }

    fun skipAlarmForToday(alarmId: Long, occurrenceMillis: Long? = null) {
        viewModelScope.launch {
            val updated = repository.skipAlarmForToday(alarmId, occurrenceMillis)
            clockTickFlow.value = System.currentTimeMillis()
            if (updated != null) {
                val label = updated.label.ifBlank { "Alarm" }
                _messages.emit(UiMessage.Info("Turned off $label for today"))
            }
        }
    }

    // --- Settings & Pre-Alarm Notification ---

    fun openSettings() {
        showSettingsFlow.value = true
    }

    fun closeSettings() {
        showSettingsFlow.value = false
    }

    fun setPreAlarmNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setPreAlarmNotificationEnabled(enabled)
            repository.rescheduleAllEnabledAlarms()
        }
    }

    fun setPreAlarmLeadMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setPreAlarmLeadMinutes(minutes)
            repository.rescheduleAllEnabledAlarms()
        }
    }

    fun setMainThemeColor(color: MainThemeColor) {
        viewModelScope.launch {
            settingsRepository.setMainThemeColor(color)
            val latest = settingsRepository.getSettingsOnce()
            dawnApp.markLauncherIconPending(
                mainThemeColor = latest.mainThemeColor,
                accentColor = latest.accentColor
            )
        }
    }

    fun setAccentColor(color: AccentColor) {
        viewModelScope.launch {
            settingsRepository.setAccentColor(color)
            val latest = settingsRepository.getSettingsOnce()
            dawnApp.markLauncherIconPending(
                mainThemeColor = latest.mainThemeColor,
                accentColor = latest.accentColor
            )
        }
    }

    fun resetThemeDefaults() {
        viewModelScope.launch {
            settingsRepository.resetThemeDefaults()
            dawnApp.markLauncherIconPending(
                mainThemeColor = MainThemeColor.DEFAULT,
                accentColor = AccentColor.AMBER
            )
        }
    }

    fun setTimeFormatPreference(preference: TimeFormatPreference) {
        viewModelScope.launch {
            settingsRepository.setTimeFormatPreference(preference)
            repository.rescheduleAllEnabledAlarms()
        }
    }

    fun sendPreviewPreAlarmNotification() {
        val state = uiState.value
        val next = state.nextAlarm
        val targetAlarm = next?.alarm ?: AlarmEntity(
            id = -1L,
            hour = 7,
            minute = 0,
            label = "Morning Wakeup",
            enabled = true,
            repeatDaysMask = AlarmTimeCalculator.WEEKDAYS_MASK,
            soundUri = SoundCatalog.defaultSound(getApplication()).uriString,
            soundTitle = "Dawn Horizon"
        )
        val occurrenceMillis = next?.triggerMillis ?: AlarmTimeCalculator.computeNextTriggerMillis(
            hour = targetAlarm.hour,
            minute = targetAlarm.minute,
            repeatDaysMask = targetAlarm.repeatDaysMask
        )
        val posted = PreAlarmNotificationHelper.showUpcomingNotification(
            context = getApplication(),
            alarm = targetAlarm,
            occurrenceMillis = occurrenceMillis,
            leadMinutes = state.appSettings.preAlarmLeadMinutes,
            isPreview = true,
            accentColor = state.appSettings.accentColor,
            timeFormatPreference = state.appSettings.timeFormatPreference
        )
        viewModelScope.launch {
            if (posted) {
                _messages.emit(UiMessage.Info("Preview notification sent to status bar"))
            } else {
                _messages.emit(UiMessage.Info("Enable notification permission to preview in status bar"))
            }
        }
    }

    fun openNewAlarmEditor() {
        val cal = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
        }
        val defaultSound = SoundCatalog.defaultSound(getApplication())
        editorDraftFlow.value = AlarmDraft(
            id = 0L,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            label = "",
            tag = "",
            enabled = true,
            repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
            soundUri = defaultSound.uriString,
            soundTitle = defaultSound.title,
            soundSource = defaultSound.source,
            vibrate = true,
            gradualVolume = true,
            volumePercent = 85,
            snoozeMinutes = 10,
            preAlarmNotification = true,
            deleteAfterRinging = false,
            autoSilenceMinutes = 10,
            dismissChallenge = DismissChallenge.NONE,
            intensity = AlarmIntensity.BALANCED
        )
    }

    fun openEditAlarm(alarm: AlarmEntity) {
        editorDraftFlow.value = AlarmDraft(
            id = alarm.id,
            hour = alarm.hour,
            minute = alarm.minute,
            label = alarm.label,
            tag = alarm.tag,
            enabled = alarm.enabled,
            repeatDaysMask = alarm.repeatDaysMask,
            soundUri = alarm.soundUri,
            soundTitle = alarm.soundTitle,
            soundSource = SoundSource.fromWire(alarm.soundSource),
            vibrate = alarm.vibrate,
            gradualVolume = alarm.gradualVolume,
            volumePercent = alarm.volumePercent,
            snoozeMinutes = alarm.snoozeMinutes,
            preAlarmNotification = alarm.preAlarmNotification,
            deleteAfterRinging = alarm.deleteAfterRinging,
            autoSilenceMinutes = alarm.autoSilenceMinutes,
            dismissChallenge = DismissChallenge.fromWire(alarm.dismissChallenge),
            intensity = AlarmIntensity.fromWire(alarm.intensity)
        )
    }

    fun updateDraft(transform: (AlarmDraft) -> AlarmDraft) {
        editorDraftFlow.update { current -> current?.let(transform) }
    }

    fun closeEditor() {
        previewPlayer.stop()
        editorDraftFlow.value = null
    }

    fun saveDraft() {
        val draft = editorDraftFlow.value ?: return
        viewModelScope.launch {
            val isOneTime = draft.repeatDaysMask == AlarmTimeCalculator.ONCE_MASK
            val entity = AlarmEntity(
                id = draft.id,
                hour = draft.hour,
                minute = draft.minute,
                label = draft.label.trim(),
                tag = draft.tag.trim(),
                enabled = true,
                repeatDaysMask = draft.repeatDaysMask,
                soundUri = draft.soundUri,
                soundTitle = draft.soundTitle,
                soundSource = draft.soundSource.wireName,
                vibrate = draft.vibrate,
                gradualVolume = draft.gradualVolume,
                volumePercent = draft.volumePercent,
                snoozeMinutes = draft.snoozeMinutes,
                preAlarmNotification = draft.preAlarmNotification,
                deleteAfterRinging = isOneTime && draft.deleteAfterRinging,
                autoSilenceMinutes = draft.autoSilenceMinutes,
                dismissChallenge = draft.dismissChallenge.wireName,
                intensity = draft.intensity.wireName
            )
            repository.upsertAlarm(entity)
            clockTickFlow.value = System.currentTimeMillis()
            previewPlayer.stop()
            editorDraftFlow.value = null
            val trigger = AlarmTimeCalculator.computeNextTriggerMillis(
                entity.hour,
                entity.minute,
                entity.repeatDaysMask
            )
            _messages.emit(
                UiMessage.Info("Alarm set ${AlarmTimeCalculator.formatCountdown(trigger)}")
            )
        }
    }

    fun deleteDraftAlarm() {
        val draft = editorDraftFlow.value ?: return
        if (draft.id <= 0L) {
            closeEditor()
            return
        }
        viewModelScope.launch {
            val existing = repository.getAlarmById(draft.id)
            if (existing != null) {
                repository.deleteAlarm(existing)
                _messages.emit(UiMessage.UndoBulkDelete("Alarm deleted", listOf(existing)))
            }
            previewPlayer.stop()
            editorDraftFlow.value = null
        }
    }

    fun testRingDraft() {
        val draft = editorDraftFlow.value ?: return
        val context = getApplication<Application>()
        previewPlayer.stop()
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_TEST_RING
            putExtra(AlarmService.EXTRA_ALARM_ID, draft.id)
            putExtra(AlarmService.EXTRA_TEST_LABEL, draft.label.ifBlank { "Test Alarm" })
            putExtra(AlarmService.EXTRA_TEST_SOUND_URI, draft.soundUri)
            putExtra(AlarmService.EXTRA_TEST_SOUND_TITLE, draft.soundTitle)
            putExtra(AlarmService.EXTRA_TEST_VIBRATE, draft.vibrate)
            putExtra(AlarmService.EXTRA_TEST_GRADUAL, draft.gradualVolume)
            putExtra(AlarmService.EXTRA_TEST_VOLUME, draft.volumePercent)
            putExtra(AlarmService.EXTRA_TEST_SNOOZE, draft.snoozeMinutes)
            putExtra(AlarmService.EXTRA_TEST_AUTO_SILENCE, draft.autoSilenceMinutes)
            putExtra(AlarmService.EXTRA_TEST_DISMISS_CHALLENGE, draft.dismissChallenge.wireName)
            putExtra(AlarmService.EXTRA_TEST_INTENSITY, draft.intensity.wireName)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    // --- Bulk Edit Mode ---

    fun enterBulkEditMode(initialSelectedId: Long? = null) {
        isBulkModeFlow.value = true
        selectedIdsFlow.value = if (initialSelectedId != null) setOf(initialSelectedId) else emptySet()
    }

    fun exitBulkEditMode() {
        isBulkModeFlow.value = false
        selectedIdsFlow.value = emptySet()
        bulkSheetTypeFlow.value = null
    }

    fun toggleSelectedId(id: Long) {
        selectedIdsFlow.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAllAlarms() {
        selectedIdsFlow.value = uiState.value.alarms.map { it.id }.toSet()
    }

    fun selectEnabledAlarms() {
        selectedIdsFlow.value = uiState.value.alarms.filter { it.enabled }.map { it.id }.toSet()
    }

    fun selectDisabledAlarms() {
        selectedIdsFlow.value = uiState.value.alarms.filter { !it.enabled }.map { it.id }.toSet()
    }

    fun selectWeekdayAlarms() {
        selectedIdsFlow.value = uiState.value.alarms
            .filter { (it.repeatDaysMask and AlarmTimeCalculator.WEEKDAYS_MASK) != 0 }
            .map { it.id }
            .toSet()
    }

    fun toggleSelectedIds(ids: Set<Long>) {
        if (ids.isEmpty()) return
        selectedIdsFlow.update { current ->
            if (ids.all { it in current }) current - ids else current + ids
        }
    }

    fun clearSelection() {
        selectedIdsFlow.value = emptySet()
    }

    fun bulkSetEnabled(enabled: Boolean) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkSetEnabled(ids, enabled)
            clockTickFlow.value = System.currentTimeMillis()
            val verb = if (enabled) "enabled" else "paused"
            _messages.emit(UiMessage.Info("${ids.size} alarm(s) $verb"))
        }
    }

    fun openBulkSheet(type: BulkSheetType) {
        if (uiState.value.selectedIds.isEmpty()) return
        bulkSheetTypeFlow.value = type
    }

    fun closeBulkSheet() {
        bulkSheetTypeFlow.value = null
    }

    fun bulkShiftTime(deltaMinutes: Int) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty() || deltaMinutes == 0) return
        viewModelScope.launch {
            repository.bulkShiftTime(ids, deltaMinutes)
            clockTickFlow.value = System.currentTimeMillis()
            bulkSheetTypeFlow.value = null
            val sign = if (deltaMinutes > 0) "+" else ""
            _messages.emit(UiMessage.Info("Shifted ${ids.size} alarm(s) by ${sign}${deltaMinutes}m"))
        }
    }

    fun bulkSetRepeatMask(mask: Int) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkSetRepeatMask(ids, mask)
            clockTickFlow.value = System.currentTimeMillis()
            bulkSheetTypeFlow.value = null
            _messages.emit(UiMessage.Info("Updated schedule for ${ids.size} alarm(s)"))
        }
    }

    fun confirmBulkDelete() {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val deleted = repository.bulkDelete(ids)
            clockTickFlow.value = System.currentTimeMillis()
            exitBulkEditMode()
            _messages.emit(
                UiMessage.UndoBulkDelete("Deleted ${deleted.size} alarm(s)", deleted)
            )
        }
    }

    fun restoreDeletedAlarms(alarms: List<AlarmEntity>) {
        viewModelScope.launch {
            repository.restoreAlarms(alarms)
            clockTickFlow.value = System.currentTimeMillis()
        }
    }

    // --- Sound Picker & Custom Sounds ---

    fun openSoundPicker(target: SoundPickerTarget) {
        soundPickerTargetFlow.value = target
    }

    fun closeSoundPicker() {
        previewPlayer.stop()
        soundPickerTargetFlow.value = null
    }

    fun applySelectedSound(sound: AlarmSoundOption) {
        when (val target = soundPickerTargetFlow.value) {
            is SoundPickerTarget.SingleDraft -> {
                updateDraft {
                    it.copy(
                        soundUri = sound.uriString,
                        soundTitle = sound.title,
                        soundSource = sound.source
                    )
                }
                closeSoundPicker()
            }
            is SoundPickerTarget.BulkSelection -> {
                viewModelScope.launch {
                    repository.bulkSetSound(target.ids, sound)
                    closeSoundPicker()
                    _messages.emit(
                        UiMessage.Info("Applied \"${sound.title}\" to ${target.ids.size} alarm(s)")
                    )
                }
            }
            is SoundPickerTarget.LibraryBrowse, null -> {
                closeSoundPicker()
            }
        }
    }

    fun importCustomAudioUri(uri: Uri) {
        viewModelScope.launch {
            val imported = repository.importCustomAudio(uri)
            val option = AlarmSoundOption(
                uriString = imported.uriString,
                title = imported.title,
                source = SoundSource.CUSTOM,
                subtitle = SoundCatalog.formatDuration(imported.durationMs),
                customSoundId = imported.id,
                durationMs = imported.durationMs
            )
            when (val target = soundPickerTargetFlow.value) {
                is SoundPickerTarget.SingleDraft -> {
                    updateDraft {
                        it.copy(
                            soundUri = option.uriString,
                            soundTitle = option.title,
                            soundSource = SoundSource.CUSTOM
                        )
                    }
                }
                is SoundPickerTarget.BulkSelection -> {
                    repository.bulkSetSound(target.ids, option)
                    _messages.emit(
                        UiMessage.Info("Imported & applied \"${option.title}\" to ${target.ids.size} alarm(s)")
                    )
                }
                else -> Unit
            }
            _messages.emit(UiMessage.Info("Added \"${imported.title}\" to custom sounds"))
        }
    }

    fun renameCustomSound(id: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameCustomSound(id, newTitle)
        }
    }

    fun deleteCustomSound(sound: CustomSoundEntity) {
        viewModelScope.launch {
            repository.deleteCustomSound(sound)
            previewPlayer.stop()
            _messages.emit(UiMessage.Info("Removed \"${sound.title}\""))
        }
    }

    fun togglePreview(uriString: String) {
        previewPlayer.togglePreview(uriString)
    }

    fun stopPreview() {
        previewPlayer.stop()
    }

    override fun onCleared() {
        previewPlayer.stop()
        super.onCleared()
    }
}
