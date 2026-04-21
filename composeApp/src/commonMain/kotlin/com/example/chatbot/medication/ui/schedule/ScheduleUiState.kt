package com.example.chatbot.medication.ui.schedule

import com.example.chatbot.medication.ui.home.ScheduleItem
import kotlinx.datetime.LocalDate

/**
 * A single calendar-date bucket on the Schedule list.
 *
 *  - [headerLabel] is the primary line the user reads — friendly
 *    relative text for today/tomorrow/yesterday, weekday + date
 *    otherwise (e.g. `"Thu, Apr 23"`).
 *  - [secondaryLabel] is an optional subline shown beneath the
 *    primary label when the two don't already carry the same
 *    information. For example: for `"Today"` the secondary line
 *    shows the actual date so the user can sanity-check; for the
 *    non-relative case it's `null` because the primary line already
 *    contains the date.
 *  - [items] are the appointment rows that fall on this date, in
 *    chronological order. They're typed as
 *    [ScheduleItem.AppointmentItem] so we can render them with the
 *    existing [com.example.chatbot.medication.ui.home.AppointmentTimelineItem]
 *    — no duplicate row composable.
 */
data class ScheduleGroup(
    val date: LocalDate,
    val headerLabel: String,
    val secondaryLabel: String?,
    val items: List<ScheduleItem.AppointmentItem>,
)

/**
 * What the `ScheduleScreen` renders from.
 *
 * Sealed hierarchy so the screen's `when` is exhaustive, matching
 * the Home-screen convention — adding a new state (e.g. a search
 * filter, a per-type tab) forces a deliberate UI branch.
 *
 * Scope for v1: appointments only. Medications repeat across their
 * course and already appear on the Home timeline every day of the
 * course; surfacing them again here would double-count without
 * adding information. A future iteration can bring medication
 * occurrences into the same groups, but that needs the day-expand
 * logic that [com.example.chatbot.medication.ui.home.HomeViewModel]
 * does — easier to lift once the appointment view has shipped.
 */
sealed interface ScheduleUiState {
    data object Loading : ScheduleUiState
    data object Empty : ScheduleUiState
    data class Success(val groups: List<ScheduleGroup>) : ScheduleUiState
}
