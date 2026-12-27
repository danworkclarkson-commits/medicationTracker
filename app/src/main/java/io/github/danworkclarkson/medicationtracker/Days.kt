package io.github.danworkclarkson.medicationtracker

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime

/** Start of the next calendar day; correct on days when the clocks change. */
fun nextMidnight(now: ZonedDateTime): ZonedDateTime =
    now.toLocalDate().plusDays(1).atStartOfDay(now.zone)

/** Monday-first weeks for a month, with null for cells outside it. */
fun monthWeeks(month: YearMonth): List<List<LocalDate?>> {
    val blanks = month.atDay(1).dayOfWeek.value - 1
    val cells = List<LocalDate?>(blanks) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
}

/** A day counts as missed only if it is over and falls after tracking began. */
fun isMissed(day: LocalDate, today: LocalDate, firstDay: LocalDate?, taken: Set<LocalDate>): Boolean =
    firstDay != null && day > firstDay && day < today && day !in taken

/** Today's reminder time if it is still useful, otherwise tomorrow's. */
fun nextReminder(now: ZonedDateTime, time: LocalTime, takenToday: Boolean): ZonedDateTime {
    val today = now.toLocalDate()
    val day = if (!takenToday && now.toLocalTime() < time) today else today.plusDays(1)
    return day.atTime(time).atZone(now.zone)
}

/** Once a day at most, including late if the phone was off at the reminder time. */
fun reminderDue(now: ZonedDateTime, time: LocalTime, enabled: Boolean, takenToday: Boolean, lastShown: LocalDate?): Boolean =
    enabled && !takenToday && now.toLocalTime() >= time && lastShown != now.toLocalDate()
