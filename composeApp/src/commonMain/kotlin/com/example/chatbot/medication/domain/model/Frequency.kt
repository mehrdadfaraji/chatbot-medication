package com.example.chatbot.medication.domain.model

/**
 * How often a medication is taken per day.
 *
 * Modelled as an enum — not an `Int` — on purpose: when the AI parser
 * in Phase 4 maps natural-language input ("twice a day", "every eight
 * hours") to a [Frequency], an enum gives us a **closed vocabulary**
 * the model can't hallucinate outside of. Any incoming value either
 * matches one of these cases or fails validation up front, instead of
 * quietly landing a bogus `7-times-daily` in the database.
 *
 * [CUSTOM] is the escape hatch for schedules that don't fit the common
 * cadences (odd-hour protocols, PRN "as needed" doses with fixed
 * times). In that mode [timesPerDay] is `0` — the user is expected to
 * set the [com.example.chatbot.medication.domain.model.MedicationAlarm.times]
 * list explicitly, and the scheduler returns an empty default.
 */
enum class Frequency(val timesPerDay: Int, val label: String) {
    ONCE_DAILY(1, "Once daily"),
    TWICE_DAILY(2, "Twice daily"),
    THREE_TIMES_DAILY(3, "Three times daily"),
    FOUR_TIMES_DAILY(4, "Four times daily"),
    CUSTOM(0, "Custom"),
}
