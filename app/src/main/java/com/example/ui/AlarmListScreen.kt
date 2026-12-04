package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AlarmEntity
import com.example.data.AlarmTimeCalculator
import com.example.data.DismissChallenge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DawnAppRoot(viewModel: AlarmViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            when (message) {
                is UiMessage.Info -> {
                    snackbarHostState.showSnackbar(
                        message = message.text,
                        duration = SnackbarDuration.Short
                    )
                }
                is UiMessage.UndoBulkDelete -> {
                    val result = snackbarHostState.showSnackbar(
                        message = message.text,
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreDeletedAlarms(message.deletedAlarms)
                    }
                }
            }
        }
    }

    val currentSoundTarget = state.soundPickerTarget
    val currentDraft = state.editorDraft

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = listOf(currentSoundTarget != null, currentDraft != null, state.showSettings),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen_switcher"
        ) { flags ->
            val showSoundPicker = flags[0]
            val showEditor = flags[1]
            val showSettings = flags[2]
            when {
                showSoundPicker && currentSoundTarget != null -> {
                    val selectedUri = when (currentSoundTarget) {
                        is SoundPickerTarget.SingleDraft -> currentDraft?.soundUri
                        else -> null
                    }
                    val title = when (currentSoundTarget) {
                        is SoundPickerTarget.BulkSelection ->
                            "Sound for ${currentSoundTarget.ids.size} alarm(s)"
                        is SoundPickerTarget.LibraryBrowse -> "Sound Library"
                        is SoundPickerTarget.SingleDraft -> stringResource(R.string.sound_library_title)
                    }
                    SoundPickerScreen(
                        title = title,
                        selectedUri = selectedUri,
                        builtInSounds = state.builtInSounds,
                        customSounds = state.customSounds,
                        systemSounds = state.systemSounds,
                        playingPreviewUri = state.playingPreviewUri,
                        isBrowseOnly = currentSoundTarget is SoundPickerTarget.LibraryBrowse,
                        onTogglePreview = viewModel::togglePreview,
                        onStopPreview = viewModel::stopPreview,
                        onSelectSound = viewModel::applySelectedSound,
                        onImportAudioUri = viewModel::importCustomAudioUri,
                        onRenameCustomSound = viewModel::renameCustomSound,
                        onDeleteCustomSound = viewModel::deleteCustomSound,
                        onBack = viewModel::closeSoundPicker
                    )
                }

                showEditor && currentDraft != null -> {
                    AlarmEditorScreen(
                        draft = currentDraft,
                        preAlarmEnabled = state.appSettings.preAlarmNotificationEnabled,
                        preAlarmLeadMinutes = state.appSettings.preAlarmLeadMinutes,
                        timeFormatPreference = state.appSettings.timeFormatPreference,
                        existingTags = state.existingTags,
                        onUpdateDraft = viewModel::updateDraft,
                        onOpenSoundPicker = {
                            viewModel.openSoundPicker(SoundPickerTarget.SingleDraft)
                        },
                        onTestRing = viewModel::testRingDraft,
                        onDelete = viewModel::deleteDraftAlarm,
                        onSave = viewModel::saveDraft,
                        onPermissionGranted = viewModel::rescheduleAll,
                        onClose = viewModel::closeEditor
                    )
                }

                showSettings -> {
                    SettingsScreen(
                        settings = state.appSettings,
                        nextAlarm = state.nextAlarm,
                        snackbarHostState = snackbarHostState,
                        onSelectMainTheme = viewModel::setMainThemeColor,
                        onSelectAccentColor = viewModel::setAccentColor,
                        onResetThemeDefaults = viewModel::resetThemeDefaults,
                        onSelectTimeFormat = viewModel::setTimeFormatPreference,
                        onTogglePreAlarmEnabled = viewModel::setPreAlarmNotificationEnabled,
                        onChangeLeadMinutes = viewModel::setPreAlarmLeadMinutes,
                        onSendPreviewNotification = viewModel::sendPreviewPreAlarmNotification,
                        onTurnOffAlarmForToday = viewModel::skipAlarmForToday,
                        onBack = viewModel::closeSettings
                    )
                }

                else -> {
                    AlarmDashboardScreen(
                        state = state,
                        snackbarHostState = snackbarHostState,
                        onNewAlarm = viewModel::openNewAlarmEditor,
                        onOpenAlarm = viewModel::openEditAlarm,
                        onToggleAlarm = viewModel::toggleAlarmEnabled,
                        onResumeSkipped = viewModel::resumeSkippedAlarm,
                        onOpenSoundLibrary = {
                            viewModel.openSoundPicker(SoundPickerTarget.LibraryBrowse)
                        },
                        onOpenSettings = viewModel::openSettings,
                        onEnterBulkEdit = viewModel::enterBulkEditMode,
                        onExitBulkEdit = viewModel::exitBulkEditMode,
                        onToggleSelected = viewModel::toggleSelectedId,
                        onToggleSelectedGroup = viewModel::toggleSelectedIds,
                        onSelectAll = viewModel::selectAllAlarms,
                        onSelectEnabled = viewModel::selectEnabledAlarms,
                        onSelectDisabled = viewModel::selectDisabledAlarms,
                        onSelectWeekdays = viewModel::selectWeekdayAlarms,
                        onClearSelection = viewModel::clearSelection,
                        onBulkEnable = { viewModel.bulkSetEnabled(true) },
                        onBulkDisable = { viewModel.bulkSetEnabled(false) },
                        onBulkShift = { viewModel.openBulkSheet(BulkSheetType.SHIFT_TIME) },
                        onBulkRepeat = { viewModel.openBulkSheet(BulkSheetType.REPEAT_DAYS) },
                        onBulkSound = {
                            viewModel.openSoundPicker(
                                SoundPickerTarget.BulkSelection(state.selectedIds)
                            )
                        },
                        onBulkDelete = { viewModel.openBulkSheet(BulkSheetType.DELETE_CONFIRM) }
                    )
                }
            }
        }
    }

    when (state.bulkSheetType) {
        BulkSheetType.SHIFT_TIME -> {
            val selected = state.alarms.filter { it.id in state.selectedIds }
            BulkShiftTimeSheet(
                selectedAlarms = selected,
                timeFormatPreference = state.appSettings.timeFormatPreference,
                onApplyShift = viewModel::bulkShiftTime,
                onDismiss = viewModel::closeBulkSheet
            )
        }

        BulkSheetType.REPEAT_DAYS -> {
            BulkRepeatDaysSheet(
                selectedCount = state.selectedIds.size,
                onApplyMask = viewModel::bulkSetRepeatMask,
                onDismiss = viewModel::closeBulkSheet
            )
        }

        BulkSheetType.DELETE_CONFIRM -> {
            BulkDeleteConfirmDialog(
                selectedCount = state.selectedIds.size,
                onConfirm = viewModel::confirmBulkDelete,
                onDismiss = viewModel::closeBulkSheet
            )
        }

        null -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmDashboardScreen(
    state: AlarmUiState,
    snackbarHostState: SnackbarHostState,
    onNewAlarm: () -> Unit,
    onOpenAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onResumeSkipped: (AlarmEntity) -> Unit,
    onOpenSoundLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onEnterBulkEdit: (Long?) -> Unit,
    onExitBulkEdit: () -> Unit,
    onToggleSelected: (Long) -> Unit,
    onToggleSelectedGroup: (Set<Long>) -> Unit,
    onSelectAll: () -> Unit,
    onSelectEnabled: () -> Unit,
    onSelectDisabled: () -> Unit,
    onSelectWeekdays: () -> Unit,
    onClearSelection: () -> Unit,
    onBulkEnable: () -> Unit,
    onBulkDisable: () -> Unit,
    onBulkShift: () -> Unit,
    onBulkRepeat: () -> Unit,
    onBulkSound: () -> Unit,
    onBulkDelete: () -> Unit
) {
    if (state.isBulkEditMode) {
        BackHandler(onBack = onExitBulkEdit)
    }

    val context = LocalContext.current
    val is24Hour = state.appSettings.timeFormatPreference.resolveIs24Hour(context)
    var collapsedGroupKeys by remember { mutableStateOf(setOf<String>()) }
    val tagGroups = remember(state.alarms) {
        AlarmTimeCalculator.groupAlarmsByTag(state.alarms)
    }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    var dismissedNotifBanner by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        topBar = {
            TopAppBar(
                title = {
                    if (state.isBulkEditMode) {
                        Text(
                            text = stringResource(R.string.bulk_selected_count, state.selectedIds.size),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbTwilight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (state.isBulkEditMode) {
                        IconButton(
                            onClick = onExitBulkEdit,
                            modifier = Modifier.testTag("bulk_exit_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit bulk edit")
                        }
                    }
                },
                actions = {
                    if (state.isBulkEditMode) {
                        TextButton(
                            onClick = onExitBulkEdit,
                            modifier = Modifier.testTag("bulk_done_button")
                        ) {
                            Text(stringResource(R.string.action_done))
                        }
                    } else {
                        IconButton(
                            onClick = onOpenSoundLibrary,
                            modifier = Modifier.testTag("open_sound_library_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Manage custom sounds"
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.settings_title)
                            )
                        }
                        if (state.alarms.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = { onEnterBulkEdit(null) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .testTag("enter_bulk_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(stringResource(R.string.action_bulk_edit))
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (!state.isBulkEditMode) {
                ExtendedFloatingActionButton(
                    onClick = onNewAlarm,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.action_new_alarm)) },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("add_alarm_fab")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp)
            ) {
                // Quick Bulk Selection Strip
                AnimatedVisibility(visible = state.isBulkEditMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = onSelectAll,
                            label = { Text(stringResource(R.string.bulk_select_all)) },
                            modifier = Modifier.testTag("bulk_select_all")
                        )
                        AssistChip(
                            onClick = onSelectEnabled,
                            label = { Text(stringResource(R.string.bulk_select_enabled)) },
                            modifier = Modifier.testTag("bulk_select_enabled")
                        )
                        AssistChip(
                            onClick = onSelectDisabled,
                            label = { Text(stringResource(R.string.bulk_select_disabled)) },
                            modifier = Modifier.testTag("bulk_select_disabled")
                        )
                        AssistChip(
                            onClick = onSelectWeekdays,
                            label = { Text(stringResource(R.string.bulk_select_weekdays)) },
                            modifier = Modifier.testTag("bulk_select_weekdays")
                        )
                        if (state.selectedIds.isNotEmpty()) {
                            AssistChip(
                                onClick = onClearSelection,
                                label = { Text(stringResource(R.string.bulk_select_clear)) },
                                modifier = Modifier.testTag("bulk_select_clear")
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 8.dp,
                        bottom = if (state.isBulkEditMode) 24.dp else 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!state.isBulkEditMode) {
                        item(key = "hero_banner") {
                            NextAlarmHeroCard(
                                nextAlarm = state.nextAlarm,
                                totalCount = state.alarms.size,
                                is24Hour = is24Hour,
                                onTapNextAlarm = { summary -> onOpenAlarm(summary.alarm) }
                            )
                        }

                        if (!state.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            item(key = "exact_alarm_banner") {
                                PermissionBanner(
                                    title = stringResource(R.string.permission_exact_alarm_title),
                                    body = stringResource(R.string.permission_exact_alarm_body),
                                    ctaLabel = stringResource(R.string.permission_exact_alarm_cta),
                                    onAction = {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                )
                            }
                        }

                        if (!hasNotifPermission && !dismissedNotifBanner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            item(key = "notif_permission_banner") {
                                PermissionBanner(
                                    title = "Allow alarm alerts",
                                    body = stringResource(R.string.permission_notifications_body),
                                    ctaLabel = stringResource(R.string.permission_notifications_cta),
                                    onAction = {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    onDismiss = { dismissedNotifBanner = true }
                                )
                            }
                        }
                    }

                    if (state.alarms.isEmpty()) {
                        item(key = "empty_state") {
                            EmptyAlarmsCard(onCreateClick = onNewAlarm)
                        }
                    } else if (tagGroups.isEmpty()) {
                        items(state.alarms, key = { it.id }) { alarm ->
                            AlarmCard(
                                alarm = alarm,
                                is24Hour = is24Hour,
                                isBulkEditMode = state.isBulkEditMode,
                                isSelected = alarm.id in state.selectedIds,
                                onClick = {
                                    if (state.isBulkEditMode) {
                                        onToggleSelected(alarm.id)
                                    } else {
                                        onOpenAlarm(alarm)
                                    }
                                },
                                onLongClick = {
                                    if (!state.isBulkEditMode) {
                                        onEnterBulkEdit(alarm.id)
                                    } else {
                                        onToggleSelected(alarm.id)
                                    }
                                },
                                onToggleEnabled = { enabled -> onToggleAlarm(alarm, enabled) },
                                onResumeSkipped = { onResumeSkipped(alarm) }
                            )
                        }
                    } else {
                        tagGroups.forEach { group ->
                            val groupKey = if (group.tag.isEmpty()) {
                                "__untagged__"
                            } else {
                                group.tag.lowercase(Locale.getDefault())
                            }
                            val isCollapsed = groupKey in collapsedGroupKeys
                            val groupIds = group.alarms.map { it.id }.toSet()
                            val allGroupSelected = groupIds.isNotEmpty() &&
                                groupIds.all { it in state.selectedIds }

                            item(key = "tag_header_$groupKey") {
                                TagGroupHeader(
                                    tagName = group.tag.ifEmpty {
                                        stringResource(R.string.label_untagged_group)
                                    },
                                    isTagged = group.tag.isNotEmpty(),
                                    alarmCount = group.alarms.size,
                                    activeCount = group.alarms.count { it.enabled },
                                    isCollapsed = isCollapsed,
                                    isBulkEditMode = state.isBulkEditMode,
                                    allGroupSelected = allGroupSelected,
                                    onToggleCollapse = {
                                        collapsedGroupKeys = if (isCollapsed) {
                                            collapsedGroupKeys - groupKey
                                        } else {
                                            collapsedGroupKeys + groupKey
                                        }
                                    },
                                    onToggleGroupSelection = {
                                        onToggleSelectedGroup(groupIds)
                                    }
                                )
                            }

                            if (!isCollapsed) {
                                items(group.alarms, key = { it.id }) { alarm ->
                                    AlarmCard(
                                        alarm = alarm,
                                        is24Hour = is24Hour,
                                        isBulkEditMode = state.isBulkEditMode,
                                        isSelected = alarm.id in state.selectedIds,
                                        onClick = {
                                            if (state.isBulkEditMode) {
                                                onToggleSelected(alarm.id)
                                            } else {
                                                onOpenAlarm(alarm)
                                            }
                                        },
                                        onLongClick = {
                                            if (!state.isBulkEditMode) {
                                                onEnterBulkEdit(alarm.id)
                                            } else {
                                                onToggleSelected(alarm.id)
                                            }
                                        },
                                        onToggleEnabled = { enabled -> onToggleAlarm(alarm, enabled) },
                                        onResumeSkipped = { onResumeSkipped(alarm) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Bulk Action Dock
                AnimatedVisibility(
                    visible = state.isBulkEditMode,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    BulkActionDock(
                        selectedCount = state.selectedIds.size,
                        onEnable = onBulkEnable,
                        onDisable = onBulkDisable,
                        onShift = onBulkShift,
                        onRepeat = onBulkRepeat,
                        onSound = onBulkSound,
                        onDelete = onBulkDelete
                    )
                }
            }
        }
    }
}

@Composable
private fun NextAlarmHeroCard(
    nextAlarm: NextAlarmSummary?,
    totalCount: Int,
    is24Hour: Boolean,
    onTapNextAlarm: (NextAlarmSummary) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (nextAlarm != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .let { mod ->
                if (nextAlarm != null) mod.clickable(onClick = { onTapNextAlarm(nextAlarm) })
                else mod
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = if (nextAlarm != null) {
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        } else {
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainerLow,
                                MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        }
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            if (nextAlarm != null) {
                val formatted = AlarmTimeCalculator.formatTime(
                    nextAlarm.alarm.hour,
                    nextAlarm.alarm.minute,
                    is24Hour
                )
                val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
                val dayLabel = dayFormat.format(Date(nextAlarm.triggerMillis))
                val timeStr = listOfNotNull(formatted.mainText, formatted.period).joinToString(" ")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "NEXT ALARM • $dayLabel $timeStr",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Rings ${nextAlarm.countdownText}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val detailParts = buildList {
                            if (nextAlarm.alarm.tag.isNotBlank()) add(nextAlarm.alarm.tag)
                            if (nextAlarm.alarm.label.isNotBlank()) add(nextAlarm.alarm.label)
                            add(nextAlarm.alarm.soundTitle)
                        }
                        Text(
                            text = detailParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AlarmOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (totalCount == 0) {
                                stringResource(R.string.label_empty_title)
                            } else {
                                stringResource(R.string.label_next_alarm_none)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (totalCount == 0) {
                                "Create an alarm or import custom audio"
                            } else {
                                "Long-press any card or tap Bulk Edit to batch manage"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.AlarmOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlarmCard(
    alarm: AlarmEntity,
    is24Hour: Boolean,
    isBulkEditMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onResumeSkipped: () -> Unit
) {
    val formatted = AlarmTimeCalculator.formatTime(alarm.hour, alarm.minute, is24Hour)
    val isSkippedToday = AlarmTimeCalculator.isCurrentlySkipped(alarm)
    val repeatSummary = AlarmTimeCalculator.formatRepeatSummary(
        alarm.repeatDaysMask,
        alarm.hour,
        alarm.minute
    )

    val containerColor = when {
        isBulkEditMode && isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        alarm.enabled -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
    }

    val borderStroke = when {
        isBulkEditMode && isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        alarm.enabled -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    val primaryTextAlpha = if (alarm.enabled || isBulkEditMode) 1f else 0.52f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = borderStroke,
        tonalElevation = if (alarm.enabled) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("alarm_card_${alarm.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isBulkEditMode) {
                Icon(
                    imageVector = if (isSelected) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = if (isSelected) "Selected" else "Not selected",
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (alarm.label.isNotBlank()) {
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = primaryTextAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatted.mainText,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = primaryTextAlpha)
                    )
                    if (formatted.period != null) {
                        Text(
                            text = formatted.period,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (alarm.enabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = primaryTextAlpha)
                            },
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                // Compact 7-day strip or Once label + sound chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (alarm.repeatDaysMask == AlarmTimeCalculator.ONCE_MASK) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = repeatSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            AlarmTimeCalculator.orderedDays.forEach { day ->
                                val active = AlarmTimeCalculator.isDaySelected(
                                    alarm.repeatDaysMask,
                                    day.bit
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                active && alarm.enabled -> MaterialTheme.colorScheme.primary
                                                active -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.shortLetter,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active && alarm.enabled) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = primaryTextAlpha),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = alarm.soundTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = primaryTextAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (alarm.vibrate) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = "Vibration enabled",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (alarm.dismissChallenge == DismissChallenge.MATH.wireName) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = "Math dismiss challenge",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = primaryTextAlpha),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (isSkippedToday && !isBulkEditMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = "Off for today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        TextButton(
                            onClick = onResumeSkipped,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_resume_today),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            if (!isBulkEditMode) {
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("alarm_switch_${alarm.id}")
                )
            }
        }
    }
}

@Composable
private fun BulkActionDock(
    selectedCount: Int,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onShift: () -> Unit,
    onRepeat: () -> Unit,
    onSound: () -> Unit,
    onDelete: () -> Unit
) {
    val enabled = selectedCount > 0
    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 10.dp,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BulkDockButton(
                    icon = Icons.Rounded.PlayCircleOutline,
                    label = stringResource(R.string.action_enable_all),
                    enabled = enabled,
                    onClick = onEnable,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bulk_action_enable")
                )
                BulkDockButton(
                    icon = Icons.Rounded.PauseCircleOutline,
                    label = stringResource(R.string.action_disable_all),
                    enabled = enabled,
                    onClick = onDisable,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bulk_action_disable")
                )
                BulkDockButton(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.action_delete),
                    enabled = enabled,
                    tint = MaterialTheme.colorScheme.error,
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bulk_action_delete")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BulkDockButton(
                    icon = Icons.Rounded.Schedule,
                    label = stringResource(R.string.action_shift_time),
                    enabled = enabled,
                    onClick = onShift,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bulk_action_shift")
                )
                BulkDockButton(
                    icon = Icons.Rounded.Repeat,
                    label = stringResource(R.string.action_repeat),
                    enabled = enabled,
                    onClick = onRepeat,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bulk_action_repeat")
                )
                BulkDockButton(
                    icon = Icons.Rounded.MusicNote,
                    label = stringResource(R.string.action_sound),
                    enabled = enabled,
                    onClick = onSound,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bulk_action_sound")
                )
            }
        }
    }
}

@Composable
private fun BulkDockButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val contentAlpha = if (enabled) 1f else 0.38f
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor.copy(alpha = if (enabled) 1f else 0.5f),
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .let { if (enabled) it.clickable(onClick = onClick) else it }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint.copy(alpha = contentAlpha),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionBanner(
    title: String,
    body: String,
    ctaLabel: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsNone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Button(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(ctaLabel, style = MaterialTheme.typography.labelMedium)
                }
                if (onDismiss != null) {
                    TextButton(onClick = onDismiss) {
                        Text("Later", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAlarmsCard(onCreateClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.label_empty_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.label_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onCreateClick) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.action_new_alarm))
            }
        }
    }
}

@Composable
private fun TagGroupHeader(
    tagName: String,
    isTagged: Boolean,
    alarmCount: Int,
    activeCount: Int,
    isCollapsed: Boolean,
    isBulkEditMode: Boolean,
    allGroupSelected: Boolean,
    onToggleCollapse: () -> Unit,
    onToggleGroupSelection: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isTagged) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleCollapse)
            .testTag(if (isTagged) "tag_group_header_$tagName" else "tag_group_header_untagged")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isTagged) {
                    Icons.AutoMirrored.Rounded.Label
                } else {
                    Icons.Rounded.Alarm
                },
                contentDescription = null,
                tint = if (isTagged) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = tagName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isTagged) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val countText = if (activeCount > 0) {
                "$activeCount active • $alarmCount"
            } else {
                "$alarmCount"
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (isBulkEditMode) {
                TextButton(
                    onClick = onToggleGroupSelection,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = if (allGroupSelected) "Deselect" else "Select",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                Icon(
                    imageVector = if (isCollapsed) {
                        Icons.Rounded.ChevronRight
                    } else {
                        Icons.Rounded.ExpandMore
                    },
                    contentDescription = if (isCollapsed) "Expand group" else "Collapse group",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
