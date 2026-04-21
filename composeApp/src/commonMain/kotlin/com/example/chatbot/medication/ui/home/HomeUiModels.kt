package com.example.chatbot.medication.ui.home

import com.example.chatbot.medication.domain.model.AppointmentType

/**
 * Data shapes the Home screen renders. Deliberately decoupled from
 * [com.example.chatbot.medication.domain.model.MedicationAlarm],
 * [com.example.chatbot.medication.domain.model.Appointment], and
 * [com.example.chatbot.medication.domain.model.DoseStatus]: the
 * ViewModel translates domain models into these UI models so that
 *  - every field is already formatted (times → "8:00 AM", progress →
 *    "Day 3 of 7") and the composable never does string work,
 *  - the UI enum carries *only* the variants the timeline renders
 *    (DUE_NOW/UPCOMING collapse to NEXT/LATER, past appointments map
 *    to [ScheduleStatus.DONE]),
 *  - tests and previews can feed the screen static fixtures without
 *    any domain objects in scope.
 *
 * Phase 5 introduces appointments alongside medications, so the row
 * model is a sealed hierarchy ([ScheduleItem.MedicationItem] /
 * [ScheduleItem.AppointmentItem]). Each variant carries only the
 * fields its renderer needs; the common triplet — [ScheduleItem.id],
 * [ScheduleItem.time], [ScheduleItem.status] — lives on the parent
 * so sorting, keying, and "is this the next one?" promotion work
 * uniformly across both types.
 */

/**
 * One row's visual state on the timeline.
 *  - [DONE] — completed. For medications this means the user tapped
 *    "taken"; for appointments it means the start time has passed.
 *    Rendered with a check-mark dot.
 *  - [NEXT] — the single row the user should look at first, highlighted.
 *    At most one item per feed is promoted to `NEXT`; the rest fall back.
 *  - [LATER] — future, no extra prompting.
 *  - [MISSED] — medication-only: alarm time passed with no "taken" tap.
 */
enum class ScheduleStatus { DONE, NEXT, LATER, MISSED }

/**
 * A single row in the unified Today feed.
 *
 * Two subtypes, one renderer per subtype — a sealed hierarchy so the
 * screen's `when` block is exhaustive (adding a third reminder kind
 * forces a deliberate UI branch) and so each subtype can carry only
 * the fields its own row needs (no null-riddled shared bag).
 */
sealed interface ScheduleItem {
    val id: String

    /** Human-formatted time, e.g. "8:00 AM". Used for both display
     *  and the primary sort key in the VM. */
    val time: String

    val status: ScheduleStatus

    /** Underlying second-of-day value used by the VM to sort items
     *  chronologically before status promotion. Not rendered. */
    val sortKey: Int

    data class MedicationItem(
        override val id: String,
        override val time: String,
        override val status: ScheduleStatus,
        override val sortKey: Int,
        val name: String,
        val dosage: String,
        val dayProgress: String,
    ) : ScheduleItem

    data class AppointmentItem(
        override val id: String,
        override val time: String,
        override val status: ScheduleStatus,
        override val sortKey: Int,
        val title: String,
        val type: AppointmentType,
        val location: String,
        val provider: String,
    ) : ScheduleItem
}

/**
 * Hero-card summary that sits above the timeline.
 *
 * The summary stays medication-focused for Phase 5: "taken" is a
 * concept we only apply to doses. [appointmentCount] is surfaced as
 * a secondary line so the user at least sees that appointments are
 * in today's plan; a unified "X of Y completed" rollup could be
 * considered later but conflates two different completion models
 * (user action vs. clock-time elapse) in a way that's easy to
 * mis-read at a glance.
 */
data class SummaryUiModel(
    val takenCount: Int,
    val totalCount: Int,
    val nextDoseTime: String?,
    val remainingCount: Int,
    val appointmentCount: Int = 0,
) {
    companion object {
        fun preview(): SummaryUiModel = SummaryUiModel(
            takenCount = 1,
            totalCount = 4,
            nextDoseTime = "12:30 PM",
            remainingCount = 3,
            appointmentCount = 1,
        )
    }
}
