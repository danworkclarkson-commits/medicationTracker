package io.github.danworkclarkson.medicationtracker

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor

/** Follows the phone's 12- or 24-hour setting. */
fun formatTime(context: Context, time: TemporalAccessor): String =
    DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a").format(time)

private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM")
private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM")

fun formatShort(day: LocalDate): String = shortDay.format(day)
fun formatLong(day: LocalDate): String = longDay.format(day)
