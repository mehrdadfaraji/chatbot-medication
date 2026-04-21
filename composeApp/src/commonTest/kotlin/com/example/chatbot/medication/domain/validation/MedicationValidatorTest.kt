package com.example.chatbot.medication.domain.validation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

class MedicationValidatorTest {

    private val today = LocalDate(2026, 4, 21)
    private val tomorrow = LocalDate(2026, 4, 22)
    private val nextWeek = LocalDate(2026, 4, 28)
    private val sampleTime = listOf(LocalTime(8, 0))

    @Test
    fun `valid alarm passes validation`() {
        val result = MedicationValidator.validate(
            name = "Amoxicillin",
            dosage = "500mg",
            times = sampleTime,
            startDate = today,
            endDate = nextWeek,
            today = today,
        )
        assertEquals(ValidationResult.Valid, result)
    }

    @Test
    fun `empty name fails with EMPTY_NAME error`() {
        val result = MedicationValidator.validate(
            name = "",
            dosage = "500mg",
            times = sampleTime,
            startDate = today,
            endDate = nextWeek,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.EMPTY_NAME in result.errors)
    }

    @Test
    fun `whitespace-only name fails with EMPTY_NAME error`() {
        val result = MedicationValidator.validate(
            name = "   ",
            dosage = "500mg",
            times = sampleTime,
            startDate = today,
            endDate = nextWeek,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.EMPTY_NAME in result.errors)
    }

    @Test
    fun `empty dosage fails with EMPTY_DOSAGE`() {
        val result = MedicationValidator.validate(
            name = "Ibuprofen",
            dosage = "",
            times = sampleTime,
            startDate = today,
            endDate = nextWeek,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.EMPTY_DOSAGE in result.errors)
    }

    @Test
    fun `empty times fails with NO_TIMES`() {
        val result = MedicationValidator.validate(
            name = "Ibuprofen",
            dosage = "400mg",
            times = emptyList(),
            startDate = today,
            endDate = nextWeek,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.NO_TIMES in result.errors)
    }

    @Test
    fun `more than 8 alarm times fails with TOO_MANY_TIMES`() {
        val result = MedicationValidator.validate(
            name = "Vitamin X",
            dosage = "1 tablet",
            times = List(9) { LocalTime(it, 0) },
            startDate = today,
            endDate = nextWeek,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.TOO_MANY_TIMES in result.errors)
    }

    @Test
    fun `end date before start fails with END_BEFORE_START`() {
        val result = MedicationValidator.validate(
            name = "Ibuprofen",
            dosage = "400mg",
            times = sampleTime,
            startDate = nextWeek,
            endDate = today,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.END_BEFORE_START in result.errors)
    }

    @Test
    fun `end date in the past fails with PAST_END_DATE`() {
        val past = LocalDate(2026, 1, 1)
        val result = MedicationValidator.validate(
            name = "Ibuprofen",
            dosage = "400mg",
            times = sampleTime,
            startDate = past,
            endDate = past,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        assertTrue(ValidationError.PAST_END_DATE in result.errors)
    }

    @Test
    fun `single-day course starting today is valid`() {
        val result = MedicationValidator.validate(
            name = "Paracetamol",
            dosage = "500mg",
            times = sampleTime,
            startDate = today,
            endDate = today,
            today = today,
        )
        assertEquals(ValidationResult.Valid, result)
    }

    @Test
    fun `multiple errors returned at once`() {
        val result = MedicationValidator.validate(
            name = "",
            dosage = "",
            times = emptyList(),
            startDate = nextWeek,
            endDate = today,
            today = today,
        )
        assertIs<ValidationResult.Invalid>(result)
        // EMPTY_NAME + EMPTY_DOSAGE + NO_TIMES + END_BEFORE_START at minimum.
        assertTrue(result.errors.size >= 4)
        assertTrue(ValidationError.EMPTY_NAME in result.errors)
        assertTrue(ValidationError.EMPTY_DOSAGE in result.errors)
        assertTrue(ValidationError.NO_TIMES in result.errors)
        assertTrue(ValidationError.END_BEFORE_START in result.errors)
    }
}
