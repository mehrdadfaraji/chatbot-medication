package com.example.chatbot.medication.ui.navigation

import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill

/**
 * Every destination the MediAlarm UI can show.
 *
 * Sealed hierarchy (not a `String` route set) because:
 *  - each screen's arguments are first-class Kotlin types; the
 *    [AddAlarm.prefill] gets handed over as a real
 *    [MedicationAlarmPrefill], not a URL-encoded JSON blob,
 *  - the compiler enforces exhaustiveness when the nav graph renders
 *    the current destination — adding a new screen breaks the
 *    compilation until every `when` handles it.
 *
 * The trade-off vs. a full navigation library is that we don't get
 * free deep-link parsing or SavedState restoration — neither of which
 * matters in Phase 2. Swapping in `navigation-compose` later is a
 * mechanical change touching only [MediAlarmNavController] and
 * [MediAlarmNavGraph].
 */
sealed interface Screen {
    data object Home : Screen
    data class AddAlarm(val prefill: MedicationAlarmPrefill? = null) : Screen
    data object AiInput : Screen
    data object MedicationsList : Screen
    data object Settings : Screen
}
