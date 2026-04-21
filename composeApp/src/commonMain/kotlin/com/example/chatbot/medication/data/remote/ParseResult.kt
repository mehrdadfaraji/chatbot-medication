package com.example.chatbot.medication.data.remote

import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry

/**
 * Every outcome the unified health-assistant parser can produce.
 *
 * Modeled as a sealed hierarchy so the call site (the ViewModel)
 * has to handle every case explicitly — there's no "maybe it
 * worked" ambiguity.
 *
 * The hierarchy splits on two axes:
 *
 *  1. **Intent** — `Medication*` / `Appointment*` (reminders) and
 *     `Pain*` / `Stiffness*` / `Activity*` / `Sleep*` (trackers).
 *     The parser's first job is intent classification; every success
 *     variant carries the intent-specific payload so the UI doesn't
 *     need any side-channel "which kind of card do I render" flag.
 *
 *  2. **Confidence / clarification** — `Success` vs
 *     `SuccessWithClarification`. Same payload shape; the only
 *     difference is the chat copy the VM posts above the parsed
 *     card. They're separate types so "the parser told us it was
 *     unsure" never collapses back into a single boolean flag a
 *     future refactor might forget to propagate.
 *
 * ### Reminders vs trackers
 *
 * Reminder successes (`Medication*` / `Appointment*`) carry a
 * **prefill** — the UI routes the user through the matching form so
 * they can review and tweak date/time/notes before the scheduler
 * writes a row. Tracker successes (`Pain*` / `Stiffness*` /
 * `Activity*` / `Sleep*`) carry a fully-formed **entry** with a
 * stamped `loggedAt`; the UI shows a compact card where "Save" writes
 * straight to the log (no form round-trip) because the entry *is* the
 * record — there's no scheduling layer.
 *
 * [NotHealthRelated] is the explicit `UNKNOWN` rejection — user said
 * something that isn't any of the six health intents.
 * [ParseError] / [NetworkError] are failure modes distinct from
 * rejection: the user's intent might well have been valid, we just
 * couldn't read the reply.
 */
sealed interface ParseResult {

    /** Confident, complete medication payload. */
    data class MedicationSuccess(
        val prefill: MedicationAlarmPrefill,
        val confidence: Double,
    ) : ParseResult

    /**
     * Mappable medication JSON but the model flagged
     * `clarificationNeeded` or confidence was below threshold.
     * UI asks the user to review before saving.
     */
    data class MedicationSuccessWithClarification(
        val prefill: MedicationAlarmPrefill,
        val confidence: Double,
    ) : ParseResult

    /** Confident, complete appointment payload. */
    data class AppointmentSuccess(
        val prefill: AppointmentPrefill,
        val confidence: Double,
    ) : ParseResult

    /** Appointment payload with clarification flag set. */
    data class AppointmentSuccessWithClarification(
        val prefill: AppointmentPrefill,
        val confidence: Double,
    ) : ParseResult

    /** Confident, complete pain log entry. */
    data class PainSuccess(
        val entry: PainEntry,
        val confidence: Double,
    ) : ParseResult

    /** Pain log with clarification flag set. */
    data class PainSuccessWithClarification(
        val entry: PainEntry,
        val confidence: Double,
    ) : ParseResult

    /** Confident, complete stiffness log entry. */
    data class StiffnessSuccess(
        val entry: StiffnessEntry,
        val confidence: Double,
    ) : ParseResult

    /** Stiffness log with clarification flag set. */
    data class StiffnessSuccessWithClarification(
        val entry: StiffnessEntry,
        val confidence: Double,
    ) : ParseResult

    /** Confident, complete activity (run/walk) log entry. */
    data class ActivitySuccess(
        val entry: ActivityEntry,
        val confidence: Double,
    ) : ParseResult

    /** Activity log with clarification flag set. */
    data class ActivitySuccessWithClarification(
        val entry: ActivityEntry,
        val confidence: Double,
    ) : ParseResult

    /** Confident, complete sleep log entry. */
    data class SleepSuccess(
        val entry: SleepEntry,
        val confidence: Double,
    ) : ParseResult

    /** Sleep log with clarification flag set. */
    data class SleepSuccessWithClarification(
        val entry: SleepEntry,
        val confidence: Double,
    ) : ParseResult

    /**
     * Model explicitly classified the input as none of the six health
     * intents (intent == UNKNOWN). UI shows a friendly "try something
     * like…" nudge.
     */
    data object NotHealthRelated : ParseResult

    /**
     * Reply couldn't be mapped to a prefill — unparseable JSON,
     * unknown enum values, malformed times, etc. [message] is
     * safe to render in a chat bubble.
     */
    data class ParseError(val message: String) : ParseResult

    /** Transport-level failure before the reply could be read. */
    data class NetworkError(val message: String) : ParseResult
}
