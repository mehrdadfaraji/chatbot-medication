package com.example.chatbot.medication.ui.navigation

import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.domain.model.trackers.ActivityPrefill
import com.example.chatbot.medication.domain.model.trackers.PainPrefill
import com.example.chatbot.medication.domain.model.trackers.SleepPrefill
import com.example.chatbot.medication.domain.model.trackers.StiffnessPrefill

/**
 * Every destination the MediAlarm UI can show.
 *
 * Sealed hierarchy (not a `String` route set) because:
 *  - each screen's arguments are first-class Kotlin types; the
 *    [AddAlarm.prefill] / [AddAppointment.prefill] / [LogPain.prefill]
 *    (et al.) get handed over as real Kotlin objects, not URL-encoded
 *    JSON blobs,
 *  - the compiler enforces exhaustiveness when the nav graph
 *    renders the current destination — adding a new screen breaks
 *    compilation until every `when` handles it.
 *
 * The trade-off vs. a full navigation library is that we don't get
 * free deep-link parsing or SavedState restoration — neither of
 * which matters in Phase 2. Swapping in `navigation-compose` later
 * is a mechanical change touching only [MediAlarmNavController] and
 * [MediAlarmNavGraph].
 */
sealed interface Screen {
    data object Home : Screen
    data class AddAlarm(val prefill: MedicationAlarmPrefill? = null) : Screen
    data class AddAppointment(val prefill: AppointmentPrefill? = null) : Screen
    data object AiInput : Screen
    data object MedicationsList : Screen

    /**
     * Full-history schedule view. Shows every saved appointment
     * grouped by date (past + today + future), so the user has a
     * place to find items that the today-only Home timeline filters
     * out. Entered from the "See all" header link on Home or from
     * the Schedule tab in the bottom nav.
     */
    data object Schedule : Screen

    /**
     * Overview of the four tracker kinds (Pain, Stiffness, Activity,
     * Sleep) + a unified "Today's log" feed. The bottom-nav slot
     * previously held [Settings]; trackers replaced it there
     * because logging is a daily activity and settings are not.
     * Settings is now reached from a gear icon on the Home header.
     */
    data object Trackers : Screen

    /**
     * The four log forms, one per tracker kind. Every one accepts
     * an optional prefill:
     *  - `null`           → fresh log entry from scratch,
     *  - `originalText`   → non-blank when the form was opened from
     *                       an AI parse; the screen shows the
     *                       kind-coloured AI banner,
     *  - `editingId`      → non-null when tapping an existing entry
     *                       on the Trackers tab to edit it; the
     *                       form routes save through
     *                       `update*` instead of `add*` and
     *                       surfaces a Delete button.
     *
     * One screen per kind (rather than a generic `LogEntry`) because
     * the field sets diverge enough — pain has an intensity slider,
     * activity has three numeric fields, sleep has a quality
     * emoji-picker — that a single parameterised form would push
     * every choice into null-riddled optionals.
     */
    data class LogPain(val prefill: PainPrefill? = null) : Screen
    data class LogStiffness(val prefill: StiffnessPrefill? = null) : Screen
    data class LogActivity(val prefill: ActivityPrefill? = null) : Screen
    data class LogSleep(val prefill: SleepPrefill? = null) : Screen

    data object Settings : Screen
}
