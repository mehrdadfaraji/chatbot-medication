package com.example.chatbot.medication.ui.format

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * UI-layer date/time formatting helpers.
 *
 * Pure commonMain — no platform imports, no locale lookups. That's a
 * deliberate trade-off: in exchange for consistent output across
 * Android/iOS (and easy snapshot testing) we give up automatic locale
 * awareness. When localisation becomes a priority these stubs are
 * the single place to swap in a platform-specific formatter via
 * expect/actual; no screen has to change.
 */

/**
 * `"2:15 PM"`-style label for an [Instant], projected into the
 * device's current timezone. Used by tracker log rows where only
 * the time-of-day is meaningful (the row already lives in "today"'s
 * group), not the date.
 */
@OptIn(ExperimentalTime::class)
fun formatInstantTime(instant: Instant): String =
    formatTime(instant.toLocalDateTime(TimeZone.currentSystemDefault()).time)

/** "8:00 AM" / "12:30 PM" — matches the design mockups. */
fun formatTime(time: LocalTime): String {
    val hour = time.hour
    val minute = time.minute
    val suffix = if (hour < 12) "AM" else "PM"
    val hour12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val minuteStr = if (minute < 10) "0$minute" else "$minute"
    return "$hour12:$minuteStr $suffix"
}

/** "Apr 21, 2026" — matches the form field mockups. */
fun formatDate(date: LocalDate): String {
    val month = shortMonthName(date.month)
    return "$month ${date.day}, ${date.year}"
}

private fun shortMonthName(month: Month): String = when (month) {
    Month.JANUARY -> "Jan"
    Month.FEBRUARY -> "Feb"
    Month.MARCH -> "Mar"
    Month.APRIL -> "Apr"
    Month.MAY -> "May"
    Month.JUNE -> "Jun"
    Month.JULY -> "Jul"
    Month.AUGUST -> "Aug"
    Month.SEPTEMBER -> "Sep"
    Month.OCTOBER -> "Oct"
    Month.NOVEMBER -> "Nov"
    Month.DECEMBER -> "Dec"
}

/**
 * Today in the device's default timezone. A function (not a `val`)
 * because the answer changes across midnight and across timezone
 * shifts — callers that snapshot it should `remember` the value for
 * the scope they care about.
 */
@OptIn(ExperimentalTime::class)
fun todayDate(): LocalDate =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

/**
 * Current wall-clock time in the device's default timezone, matched
 * to [todayDate] so `doseStatus(alarmTime, currentTime(), todayDate(), …)`
 * compares apples to apples. Same caveat as [todayDate]: this changes
 * continuously — don't call it in composition without a re-trigger.
 */
@OptIn(ExperimentalTime::class)
fun currentTime(): LocalTime =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time

/** Convenience: add [days] to a date without allocating a [DatePeriod]
 *  at every call site. */
fun LocalDate.plusDays(days: Int): LocalDate = this.plus(DatePeriod(days = days))

/**
 * Three-letter weekday name (`"Mon"` … `"Sun"`). Same rationale as
 * the rest of this file: deterministic output across platforms,
 * zero locale lookups, swap out behind expect/actual when
 * localisation becomes a priority.
 */
fun shortDayName(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "Mon"
    DayOfWeek.TUESDAY -> "Tue"
    DayOfWeek.WEDNESDAY -> "Wed"
    DayOfWeek.THURSDAY -> "Thu"
    DayOfWeek.FRIDAY -> "Fri"
    DayOfWeek.SATURDAY -> "Sat"
    DayOfWeek.SUNDAY -> "Sun"
}

/**
 * Friendly date header used by the Schedule list, e.g.
 * `"Today"` · `"Tomorrow"` · `"Yesterday"` · `"Thu, Apr 23"`.
 *
 * Relative labels for ±1 day so the list reads like an app, not a
 * spreadsheet; everything beyond that falls back to the weekday +
 * short date so the user can orient quickly without computing
 * offsets.
 */
fun formatRelativeDate(date: LocalDate, today: LocalDate): String {
    val delta = (date.toEpochDays() - today.toEpochDays()).toInt()
    return when (delta) {
        0 -> "Today"
        1 -> "Tomorrow"
        -1 -> "Yesterday"
        else -> "${shortDayName(date.dayOfWeek)}, ${formatDate(date)}"
    }
}
