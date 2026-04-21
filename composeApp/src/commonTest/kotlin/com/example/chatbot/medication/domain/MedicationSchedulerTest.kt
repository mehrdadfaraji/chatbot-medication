package com.example.chatbot.medication.domain

import com.example.chatbot.medication.domain.model.DoseStatus
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

class MedicationSchedulerTest {

    // ---------- defaultTimesFor ----------

    @Test
    fun `default times for ONCE_DAILY is 8am`() {
        val times = MedicationScheduler.defaultTimesFor(Frequency.ONCE_DAILY)
        assertEquals(listOf(LocalTime(8, 0)), times)
    }

    @Test
    fun `default times for TWICE_DAILY are 8am and 8pm`() {
        val times = MedicationScheduler.defaultTimesFor(Frequency.TWICE_DAILY)
        assertEquals(2, times.size)
        assertEquals(LocalTime(8, 0), times[0])
        assertEquals(LocalTime(20, 0), times[1])
    }

    @Test
    fun `default times for THREE_TIMES_DAILY are meal-aligned`() {
        val times = MedicationScheduler.defaultTimesFor(Frequency.THREE_TIMES_DAILY)
        assertEquals(
            listOf(LocalTime(8, 0), LocalTime(14, 0), LocalTime(20, 0)),
            times,
        )
    }

    @Test
    fun `default times for CUSTOM is empty`() {
        assertEquals(emptyList(), MedicationScheduler.defaultTimesFor(Frequency.CUSTOM))
    }

    // ---------- remainingDays ----------

    @Test
    fun `remaining days is 1 on the end date itself`() {
        val today = LocalDate(2026, 4, 21)
        assertEquals(1, MedicationScheduler.remainingDays(today, today))
    }

    @Test
    fun `remaining days is 0 after the end date`() {
        val endDate = LocalDate(2026, 4, 20)
        val today = LocalDate(2026, 4, 21)
        assertEquals(0, MedicationScheduler.remainingDays(endDate, today))
    }

    @Test
    fun `remaining days clamps to 0 for courses far in the past`() {
        assertEquals(
            0,
            MedicationScheduler.remainingDays(
                endDate = LocalDate(2020, 1, 1),
                today = LocalDate(2026, 4, 21),
            ),
        )
    }

    @Test
    fun `remaining days counts inclusively for a future end date`() {
        // 2026-04-21 through 2026-04-27 = 7 days remaining (inclusive).
        assertEquals(
            7,
            MedicationScheduler.remainingDays(
                endDate = LocalDate(2026, 4, 27),
                today = LocalDate(2026, 4, 21),
            ),
        )
    }

    // ---------- courseDuration ----------

    @Test
    fun `course duration for a 7-day course is 7`() {
        val start = LocalDate(2026, 4, 21)
        val end = LocalDate(2026, 4, 27)
        assertEquals(7, MedicationScheduler.courseDuration(start, end))
    }

    @Test
    fun `course duration for a single-day course is 1`() {
        val day = LocalDate(2026, 4, 21)
        assertEquals(1, MedicationScheduler.courseDuration(day, day))
    }

    // ---------- isActiveToday ----------

    @Test
    fun `isActiveToday is true on start date`() {
        val alarm = alarm(start = LocalDate(2026, 4, 21), end = LocalDate(2026, 4, 28))
        assertTrue(MedicationScheduler.isActiveToday(alarm, LocalDate(2026, 4, 21)))
    }

    @Test
    fun `isActiveToday is true on end date`() {
        val alarm = alarm(start = LocalDate(2026, 4, 21), end = LocalDate(2026, 4, 28))
        assertTrue(MedicationScheduler.isActiveToday(alarm, LocalDate(2026, 4, 28)))
    }

    @Test
    fun `isActiveToday is false the day after end`() {
        val alarm = alarm(start = LocalDate(2026, 4, 21), end = LocalDate(2026, 4, 28))
        assertFalse(MedicationScheduler.isActiveToday(alarm, LocalDate(2026, 4, 29)))
    }

    @Test
    fun `isActiveToday is false the day before start`() {
        val alarm = alarm(start = LocalDate(2026, 4, 21), end = LocalDate(2026, 4, 28))
        assertFalse(MedicationScheduler.isActiveToday(alarm, LocalDate(2026, 4, 20)))
    }

    // ---------- doseStatus ----------

    @Test
    fun `doseStatus is TAKEN when alarm time is in takenTimes`() {
        val status = MedicationScheduler.doseStatus(
            alarmTime = LocalTime(8, 0),
            now = LocalTime(9, 0),
            today = today,
            alarm = alarm(),
            takenTimes = setOf(LocalTime(8, 0)),
        )
        assertEquals(DoseStatus.TAKEN, status)
    }

    @Test
    fun `doseStatus is DUE_NOW within the hour after alarm time`() {
        val status = MedicationScheduler.doseStatus(
            alarmTime = LocalTime(8, 0),
            now = LocalTime(8, 30),
            today = today,
            alarm = alarm(),
        )
        assertEquals(DoseStatus.DUE_NOW, status)
    }

    @Test
    fun `doseStatus is MISSED more than an hour past alarm time`() {
        val status = MedicationScheduler.doseStatus(
            alarmTime = LocalTime(8, 0),
            now = LocalTime(10, 0),
            today = today,
            alarm = alarm(),
        )
        assertEquals(DoseStatus.MISSED, status)
    }

    @Test
    fun `doseStatus is UPCOMING within the hour before alarm time`() {
        val status = MedicationScheduler.doseStatus(
            alarmTime = LocalTime(8, 0),
            now = LocalTime(7, 30),
            today = today,
            alarm = alarm(),
        )
        assertEquals(DoseStatus.UPCOMING, status)
    }

    @Test
    fun `doseStatus is LATER far before alarm time`() {
        val status = MedicationScheduler.doseStatus(
            alarmTime = LocalTime(20, 0),
            now = LocalTime(8, 0),
            today = today,
            alarm = alarm(),
        )
        assertEquals(DoseStatus.LATER, status)
    }

    // ---------- helpers ----------

    private val today = LocalDate(2026, 4, 21)

    private fun alarm(
        id: String = "alarm-1",
        start: LocalDate = today,
        end: LocalDate = LocalDate(2026, 4, 28),
    ) = MedicationAlarm(
        id = id,
        medicationName = "Amoxicillin",
        dosage = "500 mg",
        frequency = Frequency.TWICE_DAILY,
        times = listOf(LocalTime(8, 0), LocalTime(20, 0)),
        startDate = start,
        endDate = end,
    )
}
