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
}
