package com.example.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private class WheelTickPlayer(context: Context) {
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    @Volatile
    private var loadedSoundId: Int = 0
    private var lastTickAtMs: Long = 0L

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSoundId = sampleId
            }
        }
        runCatching {
            soundPool.load(context.applicationContext, R.raw.wheel_tick, 1)
        }
    }

    fun playTick() {
        val id = loadedSoundId
        if (id == 0) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTickAtMs < 24L) return
        lastTickAtMs = now
        runCatching {
            soundPool.play(id, 0.55f, 0.55f, 1, 0, 1.0f)
        }
    }

    fun release() {
        loadedSoundId = 0
        runCatching { soundPool.release() }
    }
}

data class TwelveHourParts(
    val hour12: Int,
    val isPm: Boolean
)

fun to12HourParts(hour24: Int): TwelveHourParts {
    val normalized = hour24.coerceIn(0, 23)
    val isPm = normalized >= 12
    val hour12 = when (val mod = normalized % 12) {
        0 -> 12
        else -> mod
    }
    return TwelveHourParts(hour12 = hour12, isPm = isPm)
}

fun to24Hour(hour12: Int, isPm: Boolean): Int {
    val normalized = hour12.coerceIn(1, 12)
    return when {
        !isPm && normalized == 12 -> 0
        isPm && normalized == 12 -> 12
        isPm -> normalized + 12
        else -> normalized
    }
}

@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    onTimeChanged: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tickPlayer = remember(context) { WheelTickPlayer(context) }
    DisposableEffect(tickPlayer) {
        onDispose { tickPlayer.release() }
    }

    val currentHour by rememberUpdatedState(hour.coerceIn(0, 23))
    val currentMinute by rememberUpdatedState(minute.coerceIn(0, 59))
    val currentOnTimeChanged by rememberUpdatedState(onTimeChanged)

    val hours = remember(is24Hour) {
        if (is24Hour) (0..23).toList() else (1..12).toList()
    }
    val minutes = remember { (0..59).toList() }

    val twelveHourParts = remember(currentHour) { to12HourParts(currentHour) }
    val selectedHourIndex = if (is24Hour) {
        currentHour
    } else {
        hours.indexOf(twelveHourParts.hour12).coerceAtLeast(0)
    }

    val formattedTimeDesc = remember(currentHour, currentMinute, is24Hour) {
        if (is24Hour) {
            String.format(Locale.getDefault(), "%02d:%02d", currentHour, currentMinute)
        } else {
            val parts = to12HourParts(currentHour)
            val period = if (parts.isPm) "PM" else "AM"
            String.format(Locale.getDefault(), "%d:%02d %s", parts.hour12, currentMinute, period)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Selected time $formattedTimeDesc" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "HOURS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.2.sp
                )
                NumberScrollWheel(
                    items = hours,
                    selectedIndex = selectedHourIndex,
                    labelForItem = { value ->
                        if (is24Hour) {
                            String.format(Locale.getDefault(), "%02d", value)
                        } else {
                            value.toString()
                        }
                    },
                    onIndexSelected = { idx ->
                        val pickedHour = hours[idx]
                        val nextHour24 = if (is24Hour) {
                            pickedHour
                        } else {
                            to24Hour(pickedHour, to12HourParts(currentHour).isPm)
                        }
                        if (nextHour24 != currentHour) {
                            currentOnTimeChanged(nextHour24, currentMinute)
                        }
                    },
                    onTick = tickPlayer::playTick,
                    modifier = Modifier
                        .width(96.dp)
                        .testTag("wheel_hours")
                )
            }

            Text(
                text = ":",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp)
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "MIN",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.2.sp
                )
                NumberScrollWheel(
                    items = minutes,
                    selectedIndex = currentMinute,
                    labelForItem = { value ->
                        String.format(Locale.getDefault(), "%02d", value)
                    },
                    onIndexSelected = { idx ->
                        val pickedMinute = minutes[idx]
                        if (pickedMinute != currentMinute) {
                            currentOnTimeChanged(currentHour, pickedMinute)
                        }
                    },
                    onTick = tickPlayer::playTick,
                    modifier = Modifier
                        .width(96.dp)
                        .testTag("wheel_minutes")
                )
            }

            if (!is24Hour) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, top = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AmPmButton(
                        label = "AM",
                        selected = !twelveHourParts.isPm,
                        onClick = {
                            if (twelveHourParts.isPm) {
                                tickPlayer.playTick()
                                currentOnTimeChanged(
                                    to24Hour(twelveHourParts.hour12, isPm = false),
                                    currentMinute
                                )
                            }
                        },
                        modifier = Modifier.testTag("wheel_am_button")
                    )
                    AmPmButton(
                        label = "PM",
                        selected = twelveHourParts.isPm,
                        onClick = {
                            if (!twelveHourParts.isPm) {
                                tickPlayer.playTick()
                                currentOnTimeChanged(
                                    to24Hour(twelveHourParts.hour12, isPm = true),
                                    currentMinute
                                )
                            }
                        },
                        modifier = Modifier.testTag("wheel_pm_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun AmPmButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        modifier = modifier
            .width(60.dp)
            .height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun NumberScrollWheel(
    items: List<Int>,
    selectedIndex: Int,
    labelForItem: (Int) -> String,
    onIndexSelected: (Int) -> Unit,
    onTick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 48.dp
    val visibleCount = 5
    val wheelHeight = itemHeight * visibleCount
    val paddingVertical = itemHeight * (visibleCount / 2)

    val virtualCount = remember(items.size) { items.size * 1_000 }
    val initialVirtualIndex = remember(items.size) {
        items.size * 500 + selectedIndex.coerceIn(0, items.lastIndex)
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialVirtualIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val latestSelectedIndex by rememberUpdatedState(selectedIndex.coerceIn(0, items.lastIndex))
    val latestOnIndexSelected by rememberUpdatedState(onIndexSelected)
    val latestOnTick by rememberUpdatedState(onTick)

    val centerVirtualIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                initialVirtualIndex
            } else {
                val viewportCenter =
                    (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }?.index
                    ?: initialVirtualIndex
            }
        }
    }

    // Subtle tick haptic & click sound as centered index changes during drag/fling
    LaunchedEffect(listState) {
        var lastTickIndex = initialVirtualIndex
        snapshotFlow { centerVirtualIndex }
            .distinctUntilChanged()
            .collect { currentCenter ->
                if (currentCenter != lastTickIndex) {
                    lastTickIndex = currentCenter
                    if (listState.isScrollInProgress) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnTick()
                    }
                }
            }
    }

    // Report settled selection to caller once scrolling stops
    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.isScrollInProgress to centerVirtualIndex }
            .filter { (scrolling, _) -> !scrolling }
            .distinctUntilChanged()
            .collect { (_, settledVirtual) ->
                val actualIdx = ((settledVirtual % items.size) + items.size) % items.size
                if (actualIdx != latestSelectedIndex) {
                    latestOnIndexSelected(actualIdx)
                }
            }
    }

    // Sync wheel position if caller updates selectedIndex externally
    LaunchedEffect(selectedIndex, items.size) {
        if (!listState.isScrollInProgress) {
            val currentCenter = centerVirtualIndex
            val currentMod = ((currentCenter % items.size) + items.size) % items.size
            val targetMod = selectedIndex.coerceIn(0, items.lastIndex)
            if (currentMod != targetMod) {
                var delta = targetMod - currentMod
                if (delta > items.size / 2) delta -= items.size
                if (delta < -items.size / 2) delta += items.size
                val targetVirtual = (currentCenter + delta).coerceIn(0, virtualCount - 1)
                listState.animateScrollToItem(targetVirtual)
            }
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        modifier = modifier
            .height(wheelHeight)
            .clip(RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        // Center selection band
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
        ) {}

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = paddingVertical),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(
                count = virtualCount,
                key = { it }
            ) { virtualIndex ->
                val itemValue = items[virtualIndex % items.size]
                val distance = abs(virtualIndex - centerVirtualIndex)
                val isSelected = distance == 0

                val targetAlpha = when (distance) {
                    0 -> 1f
                    1 -> 0.55f
                    else -> 0.24f
                }
                val targetScale = when (distance) {
                    0 -> 1.0f
                    1 -> 0.88f
                    else -> 0.78f
                }
                val animatedAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    label = "wheel_item_alpha"
                )
                val animatedScale by animateFloatAsState(
                    targetValue = targetScale,
                    label = "wheel_item_scale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable {
                            coroutineScope.launch {
                                listState.animateScrollToItem(virtualIndex)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelForItem(itemValue),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        textAlign = TextAlign.Center,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .alpha(animatedAlpha)
                            .graphicsLayer {
                                scaleX = animatedScale
                                scaleY = animatedScale
                            }
                    )
                }
            }
        }

        // Top & bottom edge fade gradients
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(surfaceColor, Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, surfaceColor)
                    )
                )
        )
    }
}
