package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlarmIntensity
import com.example.data.AlarmTimeCalculator
import com.example.data.DismissChallenge
import com.example.data.SoundSource
import com.example.data.TimeFormatPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorScreen(
    draft: AlarmDraft,
    preAlarmEnabled: Boolean,
    preAlarmLeadMinutes: Int = 30,
    timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM,
    existingTags: List<String> = emptyList(),
    onUpdateDraft: ((AlarmDraft) -> AlarmDraft) -> Unit,
    onOpenSoundPicker: () -> Unit,
    onTestRing: () -> Unit,
    onDelete: () -> Unit,
    onSave: () -> Unit,
    onPermissionGranted: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val is24Hour = remember(context, timeFormatPreference) {
        timeFormatPreference.resolveIs24Hour(context)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onPermissionGranted()
        }
    }

    val nextTrigger = remember(draft.hour, draft.minute, draft.repeatDaysMask) {
        AlarmTimeCalculator.computeNextTriggerMillis(
            draft.hour,
            draft.minute,
            draft.repeatDaysMask
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (draft.id == 0L) "New Alarm" else "Edit Alarm",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Rings ${AlarmTimeCalculator.formatCountdown(nextTrigger)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("editor_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                    }
                },
                actions = {
                    if (draft.id > 0L) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("editor_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete alarm",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier.statusBarsPadding()
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onTestRing,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("editor_test_ring_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.action_test_ring))
                    }

                    Button(
                        onClick = {
                            if (preAlarmEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            onSave()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("editor_save_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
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
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Time Picker Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        key(is24Hour) {
                            WheelTimePicker(
                                hour = draft.hour,
                                minute = draft.minute,
                                is24Hour = is24Hour,
                                onTimeChanged = { newHour, newMinute ->
                                    onUpdateDraft { it.copy(hour = newHour, minute = newMinute) }
                                }
                            )
                        }
                    }
                }

                // Label & optional Tag (groups alarms)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draft.label,
                        onValueChange = { value ->
                            onUpdateDraft { it.copy(label = value) }
                        },
                        label = { Text("Label") },
                        placeholder = { Text(stringResource(R.string.label_alarm_label_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_label_input")
                    )

                    OutlinedTextField(
                        value = draft.tag,
                        onValueChange = { value ->
                            onUpdateDraft { it.copy(tag = value) }
                        },
                        label = { Text(stringResource(R.string.label_alarm_tag)) },
                        placeholder = { Text(stringResource(R.string.label_alarm_tag_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Label,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (draft.tag.isNotEmpty()) {
                                IconButton(
                                    onClick = { onUpdateDraft { it.copy(tag = "") } },
                                    modifier = Modifier.testTag("editor_tag_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear tag"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_tag_input")
                    )

                    if (existingTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            existingTags.forEach { existingTag ->
                                val isCurrent = draft.tag.trim().equals(existingTag, ignoreCase = true)
                                SuggestionChip(
                                    onClick = { onUpdateDraft { it.copy(tag = existingTag) } },
                                    icon = if (isCurrent) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else {
                                        {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Label,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    label = { Text(existingTag) },
                                    modifier = Modifier.testTag("editor_tag_suggestion_$existingTag")
                                )
                            }
                        }
                    }
                }

                // Repeat schedule
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.label_repeat_days),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = AlarmTimeCalculator.formatRepeatSummary(
                                    draft.repeatDaysMask,
                                    draft.hour,
                                    draft.minute
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AlarmTimeCalculator.orderedDays.forEach { day ->
                                val selected = AlarmTimeCalculator.isDaySelected(
                                    draft.repeatDaysMask,
                                    day.bit
                                )
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .clickable {
                                            onUpdateDraft {
                                                it.copy(
                                                    repeatDaysMask = AlarmTimeCalculator.toggleDay(
                                                        it.repeatDaysMask,
                                                        day.bit
                                                    )
                                                )
                                            }
                                        }
                                        .testTag("editor_day_${day.shortName}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.shortLetter,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "Once" to AlarmTimeCalculator.ONCE_MASK,
                                "Weekdays" to AlarmTimeCalculator.WEEKDAYS_MASK,
                                "Weekends" to AlarmTimeCalculator.WEEKENDS_MASK,
                                "Every day" to AlarmTimeCalculator.EVERY_DAY_MASK
                            ).forEach { (title, mask) ->
                                FilterChip(
                                    selected = draft.repeatDaysMask == mask,
                                    onClick = {
                                        onUpdateDraft { it.copy(repeatDaysMask = mask) }
                                    },
                                    label = { Text(title) }
                                )
                            }
                        }
                    }
                }

                // Sound card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenSoundPicker)
                        .testTag("editor_sound_picker_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_sound),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = draft.soundTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val sourceBadge = when (draft.soundSource) {
                                SoundSource.BUILTIN -> "Dawn Tone"
                                SoundSource.CUSTOM -> "Custom Phone Audio"
                                SoundSource.SYSTEM -> "Phone System Ringtone"
                            }
                            Text(
                                text = sourceBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Choose sound",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Volume, Fade-In, Vibrate & Snooze
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${stringResource(R.string.label_volume)} • ${draft.volumePercent}%",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Slider(
                            value = draft.volumePercent.toFloat(),
                            onValueChange = { v ->
                                onUpdateDraft { it.copy(volumePercent = v.roundToInt()) }
                            },
                            valueRange = 10f..100f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.label_gradual_volume),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Gently increase volume over 16s",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = draft.gradualVolume,
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(gradualVolume = checked) }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Vibration,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.label_vibrate),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Switch(
                                checked = draft.vibrate,
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(vibrate = checked) }
                                }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.label_snooze_duration),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15, 20).forEach { mins ->
                                    FilterChip(
                                        selected = draft.snoozeMinutes == mins,
                                        onClick = {
                                            onUpdateDraft { it.copy(snoozeMinutes = mins) }
                                        },
                                        label = { Text("${mins}m") }
                                    )
                                }
                            }
                        }
                    }
                }

                // Alarm Options card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_alarm_options_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_alarm_options),
                            style = MaterialTheme.typography.titleMedium
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Per-alarm upcoming reminder notification toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.option_pre_alarm_title),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (preAlarmEnabled) {
                                            "Notify ${preAlarmLeadMinutes}m before ringing"
                                        } else {
                                            "Global reminders turned off in Settings"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = draft.preAlarmNotification,
                                enabled = preAlarmEnabled,
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(preAlarmNotification = checked) }
                                },
                                modifier = Modifier.testTag("editor_pre_alarm_switch")
                            )
                        }

                        // Auto-delete after ringing (for one-time alarms)
                        AnimatedVisibility(
                            visible = draft.repeatDaysMask == AlarmTimeCalculator.ONCE_MASK
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoDelete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.option_delete_after_title),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = stringResource(R.string.option_delete_after_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = draft.deleteAfterRinging,
                                    onCheckedChange = { checked ->
                                        onUpdateDraft { it.copy(deleteAfterRinging = checked) }
                                    },
                                    modifier = Modifier.testTag("editor_delete_after_switch")
                                )
                            }
                        }

                        // Alarm intensity selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.option_alarm_intensity_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AlarmIntensity.entries.forEach { intensity ->
                                    FilterChip(
                                        selected = draft.intensity == intensity,
                                        onClick = {
                                            onUpdateDraft { it.copy(intensity = intensity) }
                                        },
                                        label = { Text(intensity.label) },
                                        modifier = Modifier.testTag(
                                            "editor_intensity_${intensity.wireName}"
                                        )
                                    )
                                }
                            }
                            Text(
                                text = draft.intensity.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Dismiss challenge selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Calculate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.option_dismiss_challenge_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DismissChallenge.entries.forEach { challenge ->
                                    FilterChip(
                                        selected = draft.dismissChallenge == challenge,
                                        onClick = {
                                            onUpdateDraft { it.copy(dismissChallenge = challenge) }
                                        },
                                        label = { Text(challenge.label) },
                                        modifier = Modifier.testTag(
                                            "editor_challenge_${challenge.wireName}"
                                        )
                                    )
                                }
                            }
                        }

                        // Auto-silence timeout selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TimerOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.option_auto_silence_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    5 to "5m",
                                    10 to "10m",
                                    15 to "15m",
                                    0 to "Never"
                                ).forEach { (mins, label) ->
                                    FilterChip(
                                        selected = draft.autoSilenceMinutes == mins,
                                        onClick = {
                                            onUpdateDraft { it.copy(autoSilenceMinutes = mins) }
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("editor_auto_silence_$mins")
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
