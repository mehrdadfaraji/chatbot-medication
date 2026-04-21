package com.example.chatbot.medication.domain.validation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class AppointmentValidatorTest {

    private val today = LocalDate(2026, 4, 21)
    private val tomorrow = LocalDate(2026, 4, 22)
    private val yesterday = LocalDate(2026, 4, 20)

    @Test
    fun `valid appointment passes`() {
        val result = AppointmentValidator.validate(
            title = "Dentist Checkup",
            date = tomorrow,
            today = today,
            reminderMinutesBefore = 30,
        )
        assertEquals(AppointmentValidationResult.Valid, result)
    }

    @Test
    fun `same-day appointment passes`() {
        val result = AppointmentValidator.validate(
            title = "Blood Test",
            date = today,
            today = today,
            reminderMinutesBefore = 30,
        )
        assertEquals(AppointmentValidationResult.Valid, result)
    }

    @Test
    fun `empty title fails`() {
        val result = AppointmentValidator.validate(
            title = "",
            date = tomorrow,
            today = today,
            reminderMinutesBefore = 30,
        )
        assertIs<AppointmentValidationResult.Invalid>(result)
        assertTrue(AppointmentValidationError.EMPTY_TITLE in result.errors)
    }

    @Test
    fun `past date fails`() {
        val result = AppointmentValidator.validate(
            title = "Checkup",
            date = yesterday,
            today = today,
            reminderMinutesBefore = 30,
        )
        assertIs<AppointmentValidationResult.Invalid>(result)
        assertTrue(AppointmentValidationError.PAST_DATE in result.errors)
    }

    @Test
    fun `negative reminder fails`() {
        val result = AppointmentValidator.validate(
            title = "Checkup",
            date = tomorrow,
            today = today,
            reminderMinutesBefore = -15,
        )
        assertIs<AppointmentValidationResult.Invalid>(result)
        assertTrue(AppointmentValidationError.NEGATIVE_REMINDER in result.errors)
    }

    @Test
    fun `multiple errors collected together`() {
        val result = AppointmentValidator.validate(
            title = "",
            date = yesterday,
            today = today,
            reminderMinutesBefore = -30,
        )
        assertIs<AppointmentValidationResult.Invalid>(result)
        assertEquals(3, result.errors.size)
        assertTrue(AppointmentValidationError.EMPTY_TITLE in result.errors)
        assertTrue(AppointmentValidationError.PAST_DATE in result.errors)
        assertTrue(AppointmentValidationError.NEGATIVE_REMINDER in result.errors)
    }
}
