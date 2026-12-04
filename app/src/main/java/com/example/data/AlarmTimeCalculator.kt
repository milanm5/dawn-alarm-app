package com.example.data

import java.util.Calendar
import java.util.Locale

object AlarmTimeCalculator {
    // Bit 0 = Monday .. Bit 6 = Sunday
    const val MON_BIT = 1 shl 0
    const val TUE_BIT = 1 shl 1
    const val WED_BIT = 1 shl 2
    const val THU_BIT = 1 shl 3
    const val FRI_BIT = 1 shl 4
    const val SAT_BIT = 1 shl 5
    const val SUN_BIT = 1 shl 6

    const val ONCE_MASK = 0
    const val WEEKDAYS_MASK = MON_BIT or TUE_BIT or WED_BIT or THU_BIT or FRI_BIT
    const val WEEKENDS_MASK = SAT_BIT or SUN_BIT
    const val EVERY_DAY_MASK = WEEKDAYS_MASK or WEEKENDS_MASK

    val orderedDays = listOf(
        DaySpec(MON_BIT, "M", "Mon"),
        DaySpec(TUE_BIT, "T", "Tue"),
        DaySpec(WED_BIT, "W", "Wed"),
        DaySpec(THU_BIT, "T", "Thu"),
        DaySpec(FRI_BIT, "F", "Fri"),
        DaySpec(SAT_BIT, "S", "Sat"),
        DaySpec(SUN_BIT, "S", "Sun")
    )

    data class DaySpec(
        val bit: Int,
        val shortLetter: String,
        val shortName: String
    )

    fun isDaySelected(mask: Int, bit: Int): Boolean = (mask and bit) != 0

    fun toggleDay(mask: Int, bit: Int): Int = mask xor bit

    fun calendarDayToBit(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
        Calendar.MONDAY -> MON_BIT
        Calendar.TUESDAY -> TUE_BIT
        Calendar.WEDNESDAY -> WED_BIT
        Calendar.THURSDAY -> THU_BIT
        Calendar.FRIDAY -> FRI_BIT
        Calendar.SATURDAY -> SAT_BIT
        Calendar.SUNDAY -> SUN_BIT
        else -> MON_BIT
    }

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDaysMask: Int,
        nowMillis: Long = System.currentTimeMillis(),
        skippedOccurrenceMillis: Long = 0L
    ): Long {
        val effectiveNow = if (skippedOccurrenceMillis > nowMillis) {
            skippedOccurrenceMillis
        } else {
            nowMillis
        }

        val candidate = Calendar.getInstance().apply {
            timeInMillis = effectiveNow
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (repeatDaysMask == ONCE_MASK) {
            if (candidate.timeInMillis <= effectiveNow) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        for (offsetDays in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offsetDays)
            }
            if (check.timeInMillis <= effectiveNow) continue
            val dayBit = calendarDayToBit(check.get(Calendar.DAY_OF_WEEK))
            if (isDaySelected(repeatDaysMask, dayBit)) {
                return check.timeInMillis
            }
        }
        return candidate.timeInMillis + 24L * 60L * 60L * 1000L
    }

    fun isCurrentlySkipped(
        alarm: AlarmEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!alarm.enabled || alarm.skippedOccurrenceMillis <= nowMillis) return false
        val unskippedNext = computeNextTriggerMillis(
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDaysMask = alarm.repeatDaysMask,
            nowMillis = nowMillis,
            skippedOccurrenceMillis = 0L
        )
        return unskippedNext <= alarm.skippedOccurrenceMillis
    }

    fun formatCountdown(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMs = (triggerMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = ((diffMs + 59_999L) / 60_000L).toInt()
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            totalMinutes <= 1 -> "in less than a minute"
            days > 0 && hours > 0 -> "in ${days}d ${hours}h"
            days > 0 -> "in ${days}d"
            hours > 0 && minutes > 0 -> "in ${hours}h ${minutes}m"
            hours > 0 -> "in ${hours}h"
            else -> "in ${minutes}m"
        }
    }

    fun formatRepeatSummary(mask: Int, hour: Int, minute: Int, nowMillis: Long = System.currentTimeMillis()): String {
        return when (mask) {
            ONCE_MASK -> {
                val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val triggerCal = Calendar.getInstance().apply {
                    timeInMillis = computeNextTriggerMillis(hour, minute, ONCE_MASK, nowMillis)
                }
                if (nowCal.get(Calendar.DAY_OF_YEAR) == triggerCal.get(Calendar.DAY_OF_YEAR) &&
                    nowCal.get(Calendar.YEAR) == triggerCal.get(Calendar.YEAR)
                ) {
                    "Today"
                } else {
                    "Tomorrow"
                }
            }
            EVERY_DAY_MASK -> "Every day"
            WEEKDAYS_MASK -> "Weekdays"
            WEEKENDS_MASK -> "Weekends"
            else -> orderedDays.filter { isDaySelected(mask, it.bit) }
                .joinToString(", ") { it.shortName }
        }
    }

    fun shiftHourMinute(hour: Int, minute: Int, deltaMinutes: Int): Pair<Int, Int> {
        val totalMinutesInDay = 24 * 60
        val current = hour * 60 + minute
        val shifted = ((current + deltaMinutes) % totalMinutesInDay + totalMinutesInDay) % totalMinutesInDay
        return (shifted / 60) to (shifted % 60)
    }

    fun formatTime(hour: Int, minute: Int, is24Hour: Boolean): FormattedTime {
        return if (is24Hour) {
            FormattedTime(
                mainText = String.format(Locale.getDefault(), "%02d:%02d", hour, minute),
                period = null
            )
        } else {
            val period = if (hour < 12) "AM" else "PM"
            val hour12 = when (val h = hour % 12) {
                0 -> 12
                else -> h
            }
            FormattedTime(
                mainText = String.format(Locale.getDefault(), "%d:%02d", hour12, minute),
                period = period
            )
        }
    }

    data class FormattedTime(
        val mainText: String,
        val period: String?
    )

    data class AlarmTagGroup(
        val tag: String,
        val alarms: List<AlarmEntity>
    )

    fun extractDistinctTags(alarms: List<AlarmEntity>): List<String> {
        val seenLower = HashSet<String>()
        val result = mutableListOf<String>()
        alarms.forEach { alarm ->
            val trimmed = alarm.tag.trim()
            if (trimmed.isNotEmpty() && seenLower.add(trimmed.lowercase(Locale.getDefault()))) {
                result.add(trimmed)
            }
        }
        return result.sortedBy { it.lowercase(Locale.getDefault()) }
    }

    fun groupAlarmsByTag(alarms: List<AlarmEntity>): List<AlarmTagGroup> {
        if (alarms.none { it.tag.isNotBlank() }) {
            return emptyList()
        }
        val grouped = linkedMapOf<String, MutableList<AlarmEntity>>()
        val canonicalLabels = hashMapOf<String, String>()
        val untagged = mutableListOf<AlarmEntity>()

        alarms.forEach { alarm ->
            val trimmed = alarm.tag.trim()
            if (trimmed.isEmpty()) {
                untagged.add(alarm)
            } else {
                val key = trimmed.lowercase(Locale.getDefault())
                canonicalLabels.putIfAbsent(key, trimmed)
                grouped.getOrPut(key) { mutableListOf() }.add(alarm)
            }
        }

        val sortedGroups = grouped.entries
            .sortedBy { it.key }
            .map { (key, list) ->
                AlarmTagGroup(
                    tag = canonicalLabels[key].orEmpty(),
                    alarms = list
                )
            }
            .toMutableList()

        if (untagged.isNotEmpty()) {
            sortedGroups.add(AlarmTagGroup(tag = "", alarms = untagged))
        }
        return sortedGroups
    }
}
