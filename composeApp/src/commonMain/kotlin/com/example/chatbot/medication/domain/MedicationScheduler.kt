package com.example.chatbot.medication.domain

import com.example.chatbot.medication.domain.model.DoseStatus
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarm
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Pure, side-effect-free scheduling logic for medication courses.
 *
 * Everything here answers one of two questions:
 *  1. **What times should a given course fire?** (default or today's list)
 *  2. **What's the live status of a specific dose?** (taken / missed
 *     / due / upcoming / later)
 *
 * No coroutines, no clocks, no I/O — all temporal inputs are passed
 * in, which makes every function trivially testable with fixed dates
 * and times. This is deliberate: the scheduler is the "brain" that
 * the Android `AlarmManager` and iOS `UNUserNotificationCenter`
 * eventually schedule against, and any platform-specific time source
 * lives in those layers, not here.
 *
 * Stateless object rather than a class: there's nothing to hold, and
 * every method is a pure function of its arguments.
 */
object MedicationScheduler {

    /**
     * Opinionated default firing times for each [Frequency].
     *
     * The 8am / 2pm / 8pm anchors aren't arbitrary — they track
     * breakfast / lunch / dinner and are a common clinical
     * recommendation for improving adherence and reducing GI side
     * effects on medications taken with food. The user can override
     * these per alarm; this is just the seed the UI populates when
     * they pick a frequency.
     *
     * [Frequency.CUSTOM] returns an empty list — callers are expected
     * to fill in [MedicationAlarm.times] manually.
     */
    fun defaultTimesFor(frequency: Frequency): List<LocalTime> = when (frequency) {
        Frequency.ONCE_DAILY -> listOf(LocalTime(8, 0))
        Frequency.TWICE_DAILY -> listOf(LocalTime(8, 0), LocalTime(20, 0))
        Frequency.THREE_TIMES_DAILY -> listOf(
            LocalTime(8, 0),
            LocalTime(14, 0),
            LocalTime(20, 0),
        )
        Frequency.FOUR_TIMES_DAILY -> listOf(
            LocalTime(8, 0),
            LocalTime(12, 0),
            LocalTime(16, 0),
            LocalTime(20, 0),
        )
        Frequency.CUSTOM -> emptyList()
    }

    /**
     * Days remaining in the course, **inclusive of today**. So on the
     * last day of a 7-day course this returns `1`, not `0`, and on
     * any day after [endDate] it returns `0` (never negative).
     *
     * Uses [LocalDate.toEpochDays] which returns a `Long` in
     * kotlinx-datetime 0.7+ — we clamp to `Int` at the end because
     * medication course lengths are human-scale.
     */
    fun remainingDays(endDate: LocalDate, today: LocalDate): Int {
        val diff = endDate.toEpochDays() - today.toEpochDays() + 1
        return maxOf(0L, diff).toInt()
    }

    /**
     * Total length of the course in days, inclusive of both endpoints.
     * A course from 2026-04-21 through 2026-04-27 is **7** days.
     */
    fun courseDuration(startDate: LocalDate, endDate: LocalDate): Int =
        (endDate.toEpochDays() - startDate.toEpochDays() + 1).toInt()

    /** True if [today] falls within the inclusive `[startDate, endDate]` window. */
    fun isActiveToday(alarm: MedicationAlarm, today: LocalDate): Boolean =
        today in alarm.startDate..alarm.endDate

    /**
     * Live [DoseStatus] for a single scheduled dose.
     *
     * Status policy (hour-window defaults):
     *  - Explicitly in [takenTimes] → [DoseStatus.TAKEN].
     *  - More than 60 min past the alarm → [DoseStatus.MISSED].
     *  - 0–60 min past the alarm → [DoseStatus.DUE_NOW].
     *  - 0–60 min before the alarm → [DoseStatus.UPCOMING].
     *  - Anything further in the future → [DoseStatus.LATER].
     *
     * [today] and [alarm] are part of the signature for future
     * policies (e.g. don't compute status outside the course window,
     * apply per-alarm grace periods) — they're intentionally not read
     * today. Keeping them in the call shape means callers already
     * pass the right data when we extend the rules.
     */
    @Suppress("UNUSED_PARAMETER")
    fun doseStatus(
        alarmTime: LocalTime,
        now: LocalTime,
        today: LocalDate,
        alarm: MedicationAlarm,
        takenTimes: Set<LocalTime> = emptySet(),
    ): DoseStatus {
        if (alarmTime in takenTimes) return DoseStatus.TAKEN

        // Positive when alarm is in the future, negative when past.
        // toSecondOfDay returns Int; 3600 is one hour.
        val secondsUntil = alarmTime.toSecondOfDay() - now.toSecondOfDay()
        return when {
            secondsUntil < -3600 -> DoseStatus.MISSED
            secondsUntil < 0 -> DoseStatus.DUE_NOW
            secondsUntil < 3600 -> DoseStatus.UPCOMING
            else -> DoseStatus.LATER
        }
    }
}
