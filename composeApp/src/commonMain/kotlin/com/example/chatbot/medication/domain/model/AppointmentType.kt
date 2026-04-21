package com.example.chatbot.medication.domain.model

/**
 * The kind of health appointment a user is tracking.
 *
 * Modeled as an enum for the same reason [Frequency] is: when the AI
 * parser maps natural-language input ("dentist", "eye doctor", "blood
 * test") to an `AppointmentType`, the closed vocabulary means the
 * model can't hallucinate a value we don't understand. [CUSTOM] is
 * the catch-all for anything outside the standard buckets.
 *
 * [emoji] is attached to the type (rather than picked at render time)
 * so every rendering surface — timeline dot, type chip, detail row —
 * stays visually consistent by construction.
 */
enum class AppointmentType(val label: String, val emoji: String) {
    DOCTOR("Doctor", "\uD83C\uDFE5"),
    DENTIST("Dentist", "\uD83E\uDDB7"),
    LAB_TEST("Lab Test", "\uD83E\uDDEA"),
    EYE_CARE("Eye Care", "\uD83D\uDC41\uFE0F"),
    THERAPY("Therapy", "\uD83D\uDC86"),
    CUSTOM("Custom", "\uD83D\uDCC5"),
}
