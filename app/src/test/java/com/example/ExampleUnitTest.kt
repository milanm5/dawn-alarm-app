package com.example

import com.example.data.AlarmTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun shiftHourMinute_wrapsAcrossMidnight() {
        assertEquals(0 to 10, AlarmTimeCalculator.shiftHourMinute(23, 50, 20))
        assertEquals(23 to 40, AlarmTimeCalculator.shiftHourMinute(0, 10, -30))
        assertEquals(8 to 15, AlarmTimeCalculator.shiftHourMinute(7, 45, 30))
    }

    @Test
    fun computeNextTriggerMillis_oneTimeAlarmMovesToTomorrowIfPast() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 4, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val triggerPast = AlarmTimeCalculator.computeNextTriggerMillis(
            hour = 9,
            minute = 30,
            repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
            nowMillis = now
        )
        val triggerCal = Calendar.getInstance().apply { timeInMillis = triggerPast }
        assertEquals(5, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, triggerCal.get(Calendar.MINUTE))

        val triggerLaterToday = AlarmTimeCalculator.computeNextTriggerMillis(
            hour = 14,
            minute = 15,
            repeatDaysMask = AlarmTimeCalculator.ONCE_MASK,
            nowMillis = now
        )
        val todayCal = Calendar.getInstance().apply { timeInMillis = triggerLaterToday }
        assertEquals(4, todayCal.get(Calendar.DAY_OF_MONTH))
        assertTrue(triggerLaterToday > now)
    }

    @Test
    fun computeNextTriggerMillis_weekdaysSkipsWeekend() {
        // 2026-12-04 is Friday 10:00 AM
        val fridayMorning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 4, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Weekday 07:00 AM after Friday 10:00 AM must land on Monday Dec 7
        val nextMonday = AlarmTimeCalculator.computeNextTriggerMillis(
            hour = 7,
            minute = 0,
            repeatDaysMask = AlarmTimeCalculator.WEEKDAYS_MASK,
            nowMillis = fridayMorning
        )
        val cal = Calendar.getInstance().apply { timeInMillis = nextMonday }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun formatRepeatSummary_returnsReadablePresets() {
        assertEquals(
            "Weekdays",
            AlarmTimeCalculator.formatRepeatSummary(AlarmTimeCalculator.WEEKDAYS_MASK, 7, 0)
        )
        assertEquals(
            "Weekends",
            AlarmTimeCalculator.formatRepeatSummary(AlarmTimeCalculator.WEEKENDS_MASK, 9, 0)
        )
        assertEquals(
            "Every day",
            AlarmTimeCalculator.formatRepeatSummary(AlarmTimeCalculator.EVERY_DAY_MASK, 8, 0)
        )
        assertEquals(
            "Mon, Wed",
            AlarmTimeCalculator.formatRepeatSummary(
                AlarmTimeCalculator.MON_BIT or AlarmTimeCalculator.WED_BIT,
                8,
                0
            )
        )
    }

    @Test
    fun computeNextTriggerMillis_skipsSkippedOccurrenceAndMovesToNextDay() {
        // Thursday Dec 3, 2026 at 06:30 AM
        val thursdayEarly = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 6, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val thursdaySeven = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 7, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val next = AlarmTimeCalculator.computeNextTriggerMillis(
            hour = 7,
            minute = 0,
            repeatDaysMask = AlarmTimeCalculator.WEEKDAYS_MASK,
            nowMillis = thursdayEarly,
            skippedOccurrenceMillis = thursdaySeven
        )
        val cal = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(4, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.FRIDAY, cal.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun appSettings_defaultsToEnabledAndThirtyMinutes() {
        val defaults = com.example.data.AppSettings()
        assertTrue(defaults.preAlarmNotificationEnabled)
        assertEquals(30, defaults.preAlarmLeadMinutes)
        assertEquals(com.example.data.MainThemeColor.DEFAULT, defaults.mainThemeColor)
        assertEquals(com.example.data.AccentColor.AMBER, defaults.accentColor)
        assertEquals(com.example.data.TimeFormatPreference.SYSTEM, defaults.timeFormatPreference)
    }

    @Test
    fun appIconManager_mapsAllThemeCombinationsToValidAliases() {
        assertEquals(
            com.example.ui.theme.AppIconManager.DEFAULT_ALIAS,
            com.example.ui.theme.AppIconManager.aliasNameFor(
                com.example.data.MainThemeColor.DEFAULT,
                com.example.data.AccentColor.AMBER
            )
        )
        assertEquals(
            com.example.ui.theme.AppIconManager.DEFAULT_ALIAS,
            com.example.ui.theme.AppIconManager.aliasNameFor(
                com.example.data.MainThemeColor.OBSIDIAN,
                com.example.data.AccentColor.AMBER
            )
        )
        com.example.data.MainThemeColor.entries.forEach { main ->
            com.example.data.AccentColor.entries.forEach { accent ->
                val alias = com.example.ui.theme.AppIconManager.aliasNameFor(main, accent)
                assertTrue(
                    "Missing alias $alias for $main / $accent",
                    alias in com.example.ui.theme.AppIconManager.allAliases
                )
            }
        }
    }

    @Test
    fun wheelTimePicker_converts12HourAnd24HourBoundaries() {
        assertEquals(com.example.ui.TwelveHourParts(12, false), com.example.ui.to12HourParts(0))
        assertEquals(com.example.ui.TwelveHourParts(1, false), com.example.ui.to12HourParts(1))
        assertEquals(com.example.ui.TwelveHourParts(12, true), com.example.ui.to12HourParts(12))
        assertEquals(com.example.ui.TwelveHourParts(11, true), com.example.ui.to12HourParts(23))

        assertEquals(0, com.example.ui.to24Hour(12, isPm = false))
        assertEquals(1, com.example.ui.to24Hour(1, isPm = false))
        assertEquals(12, com.example.ui.to24Hour(12, isPm = true))
        assertEquals(23, com.example.ui.to24Hour(11, isPm = true))
    }

    @Test
    fun alarmIntensity_fromWireDefaultsToBalanced() {
        assertEquals(
            com.example.data.AlarmIntensity.GENTLE,
            com.example.data.AlarmIntensity.fromWire("GENTLE")
        )
        assertEquals(
            com.example.data.AlarmIntensity.STRONG,
            com.example.data.AlarmIntensity.fromWire("STRONG")
        )
        assertEquals(
            com.example.data.AlarmIntensity.BALANCED,
            com.example.data.AlarmIntensity.fromWire("UNKNOWN")
        )
    }

    @Test
    fun timeFormatPreference_resolvesRegionAndOverrides() {
        assertEquals(false, com.example.data.TimeFormatPreference.SYSTEM.resolveIs24Hour(false))
        assertEquals(true, com.example.data.TimeFormatPreference.SYSTEM.resolveIs24Hour(true))
        assertEquals(false, com.example.data.TimeFormatPreference.HOUR_12.resolveIs24Hour(true))
        assertEquals(true, com.example.data.TimeFormatPreference.HOUR_24.resolveIs24Hour(false))
        assertEquals(
            com.example.data.TimeFormatPreference.SYSTEM,
            com.example.data.TimeFormatPreference.fromWire("unexpected")
        )
    }

    @Test
    fun alarmTagGrouping_extractsUniqueTagsAndGroupsAlarms() {
        val sampleUri = "android.resource://com.example/tone"
        val alarms = listOf(
            com.example.data.AlarmEntity(id = 1, hour = 6, minute = 0, tag = "Work", soundUri = sampleUri, soundTitle = "Dawn"),
            com.example.data.AlarmEntity(id = 2, hour = 7, minute = 0, tag = "work", soundUri = sampleUri, soundTitle = "Dawn"),
            com.example.data.AlarmEntity(id = 3, hour = 8, minute = 0, tag = "Gym", soundUri = sampleUri, soundTitle = "Dawn"),
            com.example.data.AlarmEntity(id = 4, hour = 9, minute = 0, tag = "", soundUri = sampleUri, soundTitle = "Dawn")
        )

        val distinct = AlarmTimeCalculator.extractDistinctTags(alarms)
        assertEquals(listOf("Gym", "Work"), distinct)

        val groups = AlarmTimeCalculator.groupAlarmsByTag(alarms)
        assertEquals(3, groups.size)
        assertEquals("Gym", groups[0].tag)
        assertEquals(listOf(3L), groups[0].alarms.map { it.id })
        assertEquals("Work", groups[1].tag)
        assertEquals(listOf(1L, 2L), groups[1].alarms.map { it.id })
        assertEquals("", groups[2].tag)
        assertEquals(listOf(4L), groups[2].alarms.map { it.id })

        // When no alarms have tags, groupAlarmsByTag returns empty (flat mode)
        val untaggedOnly = listOf(
            com.example.data.AlarmEntity(id = 5, hour = 7, minute = 0, tag = "", soundUri = sampleUri, soundTitle = "Dawn")
        )
        assertTrue(AlarmTimeCalculator.groupAlarmsByTag(untaggedOnly).isEmpty())
    }
}
