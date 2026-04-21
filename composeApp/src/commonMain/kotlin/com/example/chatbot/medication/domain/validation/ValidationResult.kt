package com.example.chatbot.medication.domain.validation

/**
 * Outcome of [MedicationValidator.validate].
 *
 *  - [Valid] — all fields check out; the caller can build a
 *    [com.example.chatbot.medication.domain.model.MedicationAlarm]
 *    with no further guarding.
 *  - [Invalid] — one or more fields failed. Carries the full list of
 *    [ValidationError]s so the form can highlight every broken field
 *    at once, not just the first.
 *
 * Modelled as a sealed hierarchy so the UI can branch exhaustively in
 * a `when` and never forget a state.
 */
sealed class ValidationResult {
    data object Valid : ValidationResult()
    data class Invalid(val errors: List<ValidationError>) : ValidationResult()
}

/**
 * Catalogue of every way the medication form can be wrong. Each
 * constant carries a user-facing message so the UI layer can render
 * the error without a localisation detour — localisation can be a
 * follow-up by swapping this for a string-resource id if it becomes
 * necessary.
 */
enum class ValidationError(val message: String) {
    EMPTY_NAME("Medication name cannot be empty"),
    EMPTY_DOSAGE("Dosage cannot be empty"),
    NO_TIMES("At least one alarm time is required"),
    END_BEFORE_START("End date must be after start date"),
    PAST_END_DATE("End date cannot be in the past"),
    TOO_MANY_TIMES("Cannot have more than 8 alarms per day"),
}
