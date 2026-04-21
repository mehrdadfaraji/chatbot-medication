package com.example.chatbot.medication.domain.model.trackers

import kotlinx.serialization.Serializable

/**
 * Pre-filled form state for the four `Log*Screen`s.
 *
 * One prefill type per tracker kind — they're structurally similar
 * enough that a shared parent was tempting, but distinct enough
 * (pain has `intensity`, stiffness has `movementAbility`, activity
 * has three numeric fields, sleep has two enums) that unification
 * would push null-riddled optionals into every form. Keeping them
 * separate mirrors the existing [com.example.chatbot.medication.domain.model.MedicationAlarmPrefill]
 * / [com.example.chatbot.medication.domain.model.AppointmentPrefill]
 * split.
 *
 * ### Fields common to every prefill
 *
 *  - [originalText] — the raw natural-language input when the
 *    prefill came from the AI parser. Blank when the form was
 *    opened in edit mode from the log list; the form uses that to
 *    decide whether to show the "Filled in by AI" banner.
 *  - [editingId] — null when creating a new entry, the existing
 *    entry's id when editing. The save handler branches on this to
 *    call `add` vs `update`, and the log screen shows a trailing
 *    "Delete" action when it's non-null.
 *
 * Note there's no `loggedAt` on any prefill. Creating assigns
 * `Clock.System.now()` at save time; editing preserves the existing
 * entry's timestamp. If we later want "antedate this log", add a
 * nullable timestamp here rather than thread one through the AI
 * parser for no gain.
 *
 * ### Why `@Serializable`
 *
 * Every existing prefill is `@Serializable` so the hand-rolled nav
 * controller could be swapped for a stringly-typed nav library
 * without touching the form. We keep that contract here so the
 * trackers don't become the exception that blocks a future migration.
 */
@Serializable
data class PainPrefill(
    val originalText: String = "",
    val editingId: String? = null,
    val location: String = "",
    val type: PainType = PainType.SHARP,
    val intensity: Int = 5,
    val notes: String = "",
)

@Serializable
data class StiffnessPrefill(
    val originalText: String = "",
    val editingId: String? = null,
    val location: String = "",
    val movementAbility: MovementAbility = MovementAbility.MODERATE_MOVEMENT,
    val notes: String = "",
)

@Serializable
data class ActivityPrefill(
    val originalText: String = "",
    val editingId: String? = null,
    val kind: ActivityKind = ActivityKind.WALK,
    val distanceKm: Double = 0.0,
    val durationMinutes: Int = 0,
    val sessions: Int = 1,
    val notes: String = "",
)

@Serializable
data class SleepPrefill(
    val originalText: String = "",
    val editingId: String? = null,
    val duration: SleepDuration = SleepDuration.SEVEN_TO_EIGHT,
    val quality: SleepQuality = SleepQuality.OK,
    val notes: String = "",
)
