package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlarmEntity
import com.example.data.AlarmTimeCalculator
import com.example.data.TimeFormatPreference

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulkShiftTimeSheet(
    selectedAlarms: List<AlarmEntity>,
    timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM,
    onApplyShift: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val is24Hour = timeFormatPreference.resolveIs24Hour(LocalContext.current)
    var deltaMinutes by remember { mutableIntStateOf(15) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Shift ${selectedAlarms.size} alarm(s)",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Move selected alarm times forward or back together",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Stepper display
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FilledTonalIconButton(
                        onClick = { deltaMinutes = (deltaMinutes - 5).coerceAtLeast(-360) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bulk_shift_minus_5")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Subtract 5 minutes")
                    }

                    val sign = if (deltaMinutes > 0) "+" else ""
                    Text(
                        text = "$sign${deltaMinutes} min",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (deltaMinutes == 0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )

                    FilledTonalIconButton(
                        onClick = { deltaMinutes = (deltaMinutes + 5).coerceAtMost(360) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bulk_shift_plus_5")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add 5 minutes")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-60, -30, -15, 15, 30, 60).forEach { preset ->
                    val label = if (preset > 0) "+${preset}m" else "${preset}m"
                    FilterChip(
                        selected = deltaMinutes == preset,
                        onClick = { deltaMinutes = preset },
                        label = { Text(label) },
                        modifier = Modifier.testTag("bulk_shift_preset_$preset")
                    )
                }
            }

            if (selectedAlarms.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedAlarms.take(3).forEach { alarm ->
                        val before = AlarmTimeCalculator.formatTime(alarm.hour, alarm.minute, is24Hour)
                        val (nh, nm) = AlarmTimeCalculator.shiftHourMinute(alarm.hour, alarm.minute, deltaMinutes)
                        val after = AlarmTimeCalculator.formatTime(nh, nm, is24Hour)
                        val beforeStr = listOfNotNull(before.mainText, before.period).joinToString(" ")
                        val afterStr = listOfNotNull(after.mainText, after.period).joinToString(" ")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = alarm.label.ifBlank { "Alarm" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$beforeStr  →  $afterStr",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (selectedAlarms.size > 3) {
                        Text(
                            text = "+${selectedAlarms.size - 3} more",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = { onApplyShift(deltaMinutes) },
                    enabled = deltaMinutes != 0,
                    modifier = Modifier.testTag("bulk_shift_apply")
                ) {
                    Text("Apply Shift")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulkRepeatDaysSheet(
    selectedCount: Int,
    onApplyMask: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mask by remember { mutableIntStateOf(AlarmTimeCalculator.WEEKDAYS_MASK) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Repeat for $selectedCount alarm(s)",
                style = MaterialTheme.typography.titleLarge
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Once" to AlarmTimeCalculator.ONCE_MASK,
                    "Weekdays" to AlarmTimeCalculator.WEEKDAYS_MASK,
                    "Weekends" to AlarmTimeCalculator.WEEKENDS_MASK,
                    "Every day" to AlarmTimeCalculator.EVERY_DAY_MASK
                ).forEach { (title, presetMask) ->
                    FilterChip(
                        selected = mask == presetMask,
                        onClick = { mask = presetMask },
                        label = { Text(title) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AlarmTimeCalculator.orderedDays.forEach { day ->
                    val selected = AlarmTimeCalculator.isDaySelected(mask, day.bit)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable { mask = AlarmTimeCalculator.toggleDay(mask, day.bit) }
                            .testTag("bulk_day_${day.shortName}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.shortLetter,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = { onApplyMask(mask) },
                    modifier = Modifier.testTag("bulk_repeat_apply")
                ) {
                    Text("Apply Schedule")
                }
            }
        }
    }
}

@Composable
fun BulkDeleteConfirmDialog(
    selectedCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(stringResource(R.string.bulk_delete_title, selectedCount))
        },
        text = {
            Text(stringResource(R.string.bulk_delete_message))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("bulk_delete_confirm")
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
