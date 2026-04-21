package com.example.chatbot.medication.domain.validation

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Pure, stateless validator for the medication-alarm form.
 *
 * ### Why collect all errors instead of failing fast
 *
 * A form that rejects one error at a time makes users re-submit over
 * and over: fix name → resubmit → learn dosage is empty → fix →
 * resubmit → learn date range is wrong. Batching every violation into
 * a single [ValidationResult.Invalid] lets the UI highlight every
 * broken field on one pass.
 *
 * ### Why a singleton `object`
 *
 * There's no state to hold, no strategy to inject, and no I/O to mock.
 * Making it an `object` gives callers a stable entry point
 * (`MedicationValidator.validate(...)`) without instantiation
 * ceremony, and keeps the validator trivially importable from both
 * the form's ViewModel and the AI-parser post-processing step in
 * later phases (the parser's output is validated with the exact same
 * rules before it's persisted).
 */
object MedicationValidator {

    /** Soft cap on alarms per day — above this it's almost always bad data. */
    const val MAX_TIMES_PER_DAY: Int = 8

    fun validate(
        name: String,
        dosage: String,
        times: List<LocalTime>,
        startDate: LocalDate,
        endDate: LocalDate,
        today: LocalDate,
    ): ValidationResult {
        val errors = buildList {
            if (name.isBlank()) add(ValidationError.EMPTY_NAME)
            if (dosage.isBlank()) add(ValidationError.EMPTY_DOSAGE)
            if (times.isEmpty()) add(ValidationError.NO_TIMES)
            if (times.size > MAX_TIMES_PER_DAY) add(ValidationError.TOO_MANY_TIMES)
            if (endDate < startDate) add(ValidationError.END_BEFORE_START)
            if (endDate < today) add(ValidationError.PAST_END_DATE)
        }

        return if (errors.isEmpty()) ValidationResult.Valid
        else ValidationResult.Invalid(errors)
    }
}
