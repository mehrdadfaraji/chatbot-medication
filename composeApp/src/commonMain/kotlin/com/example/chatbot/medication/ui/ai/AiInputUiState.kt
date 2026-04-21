package com.example.chatbot.medication.ui.ai

import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry

/**
 * What the current parse round-trip produced, in a shape the UI can
 * render in one line: "if non-null, show a card; which card depends
 * on the sealed variant".
 *
 * Why a sealed type rather than nullable fields: the AI only
 * produces one result per turn, so "medication and pain at the same
 * time" is structurally impossible and we shouldn't be able to
 * express it. A single sealed slot forces the VM to pick one and
 * the screen to render the matching card exhaustively.
 *
 * ### Reminders vs trackers
 *
 * [Medication] and [Appointment] carry a **prefill** — Save routes
 * through the matching form. [Pain] / [Stiffness] / [Activity] /
 * [Sleep] carry a fully-formed **entry** with `loggedAt` already
 * stamped; Save writes directly to the repo (no form round-trip)
 * because the tracker entry *is* the record.
 */
sealed interface ParsedResult {
    data class Medication(val prefill: MedicationAlarmPrefill) : ParsedResult
    data class Appointment(val prefill: AppointmentPrefill) : ParsedResult
    data class Pain(val entry: PainEntry) : ParsedResult
    data class Stiffness(val entry: StiffnessEntry) : ParsedResult
    data class Activity(val entry: ActivityEntry) : ParsedResult
    data class Sleep(val entry: SleepEntry) : ParsedResult
}

/**
 * Snapshot the `AiInputScreen` renders from.
 *
 * The transcript, the in-flight spinner, and the parsed-card state
 * live together in one object because they all move as a unit on a
 * parse round-trip: user types → user bubble + isLoading=true → AI
 * bubble + parsedResult (or just AI bubble for rejections) +
 * isLoading=false.
 *
 * Kept as an immutable `data class` with copy-forward updates so the
 * ViewModel never leaks intermediate write states and the
 * `collectAsState` recompositions are stable.
 */
data class AiInputUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val parsedResult: ParsedResult? = null,
    val isLoading: Boolean = false,
)
