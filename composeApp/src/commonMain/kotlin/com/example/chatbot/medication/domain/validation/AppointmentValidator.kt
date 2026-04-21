package com.example.chatbot.medication.domain.validation

import kotlinx.datetime.LocalDate

/**
 * Appointment-specific validation errors. Kept in a separate enum
 * from [ValidationError] so the UI can map each group to its own
 * colour (green for medication validations, blue for appointments)
 * without an `if (error is AppointmentValidationError)` branch at
 * the render site.
 */
enum class AppointmentValidationError(val message: String) {
    EMPTY_TITLE("Appointment title cannot be empty"),
    PAST_DATE("Appointment date cannot be in the past"),
    NEGATIVE_REMINDER("Reminder time cannot be negative"),
}

/**
 * Result of validating a draft appointment. Mirrors
 * [ValidationResult] deliberately: the VM side uses the same
 * "collect all errors, then either [Valid] or [Invalid] with a list"
 * pattern so both forms can show their banners with identical UX.
 */
sealed interface AppointmentValidationResult {
    data object Valid : AppointmentValidationResult
    data class Invalid(val errors: List<AppointmentValidationError>) : AppointmentValidationResult
}

/**
 * Stateless singleton validator — same shape as [MedicationValidator].
 *
 * Time-of-day is intentionally *not* validated against "now" even
 * when `date == today`. A user editing a form at 2pm for a 3pm
 * appointment should not be blocked; the reminder-scheduler can
 * decide what to do with an imminent appointment. The validator only
 * draws the "past day" red line.
 */
object AppointmentValidator {

    fun validate(
        title: String,
        date: LocalDate,
        today: LocalDate,
        reminderMinutesBefore: Int,
    ): AppointmentValidationResult {
        val errors = mutableListOf<AppointmentValidationError>()
        if (title.isBlank()) errors.add(AppointmentValidationError.EMPTY_TITLE)
        if (date < today) errors.add(AppointmentValidationError.PAST_DATE)
        if (reminderMinutesBefore < 0) errors.add(AppointmentValidationError.NEGATIVE_REMINDER)
        return if (errors.isEmpty()) {
            AppointmentValidationResult.Valid
        } else {
            AppointmentValidationResult.Invalid(errors)
        }
    }
}
