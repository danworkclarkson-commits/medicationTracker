package io.github.danworkclarkson.medicationtracker

import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class DaysTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun monthGridStartsOnMonday() {
        val weeks = monthWeeks(YearMonth.of(2026, 12)) // 1 December 2026 is a Tuesday
        assertTrue(weeks.all { it.size == 7 })
        assertNull(weeks[0][0])
        assertEquals(d("2026-12-01"), weeks[0][1])
        assertEquals(31, weeks.flatten().count { it != null })
    }

    @Test fun midnightIsRightWhenClocksChange() {
        val now = ZonedDateTime.of(2026, 3, 29, 0, 0, 0, 0, ZoneId.of("Europe/London"))
        assertEquals(23, Duration.between(now, nextMidnight(now)).toHours())
    }

    @Test fun onlyFinishedDaysAfterTrackingBeganAreMissed() {
        val today = d("2026-12-27"); val first = d("2026-12-20"); val taken = setOf(first)
        assertTrue(isMissed(d("2026-12-26"), today, first, taken))
        assertFalse(isMissed(today, today, first, taken))
        assertFalse(isMissed(d("2026-12-19"), today, first, taken))
        assertFalse(isMissed(d("2026-12-26"), today, null, emptySet()))
    }

    private fun at(s: String) = ZonedDateTime.of(java.time.LocalDateTime.parse(s), ZoneId.of("Europe/London"))
    private val eight = java.time.LocalTime.of(20, 0)

    @Test fun reminderIsTodayUnlessTakenOrPast() {
        assertEquals(at("2026-12-27T20:00"), nextReminder(at("2026-12-27T09:00"), eight, false))
        assertEquals(at("2026-12-28T20:00"), nextReminder(at("2026-12-27T09:00"), eight, true))
        assertEquals(at("2026-12-28T20:00"), nextReminder(at("2026-12-27T20:00"), eight, false))
    }

    @Test fun remindsOnceAndOnlyIfNotTaken() {
        val today = d("2026-12-27")
        assertFalse(reminderDue(at("2026-12-27T19:59"), eight, true, false, null))
        assertTrue(reminderDue(at("2026-12-27T20:00"), eight, true, false, today.minusDays(1)))
        assertTrue(reminderDue(at("2026-12-27T21:30"), eight, true, false, null)) // phone was off
        assertFalse(reminderDue(at("2026-12-27T20:00"), eight, true, true, null))
        assertFalse(reminderDue(at("2026-12-27T21:30"), eight, true, false, today))
        assertFalse(reminderDue(at("2026-12-27T20:00"), eight, false, false, null))
    }
}
