package com.example.chatbot.medication.data.remote

import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill

/**
 * Every outcome the medication parser can produce. Modeled as a sealed
 * hierarchy so the call site (the ViewModel) has to handle every case
 * explicitly — there is no "maybe it worked" ambiguity.
 *
 * [Success] and [SuccessWithClarification] share the same payload; the
 * only difference is the message the VM shows above the parsed card.
 * They're separate types so "the parser told us it was unsure" never
 * collapses back into a single boolean flag that a future refactor
 * might forget to propagate.
 */
sealed interface ParseResult {

    /** Model returned complete, high-confidence JSON we could map. */
    data class Success(
        val prefill: MedicationAlarmPrefill,
        val confidence: Double,
    ) : ParseResult

    /**
     * Model returned mappable JSON but flagged `clarificationNeeded`
     * (or its confidence was below our threshold). Same prefill, but
     * the UI asks the user to review carefully.
     */
    data class SuccessWithClarification(
        val prefill: MedicationAlarmPrefill,
        val confidence: Double,
    ) : ParseResult

    /** Input isn't medication info (explicit rejection from the model). */
    data object NotMedication : ParseResult

    /**
     * Model replied, but the reply couldn't be turned into a usable
     * prefill — unparseable JSON, unknown frequency, malformed times,
     * etc. User-facing [message] is safe to show in a chat bubble.
     */
    data class ParseError(val message: String) : ParseResult

    /** Transport-level failure before we could even read the reply. */
    data class NetworkError(val message: String) : ParseResult
}
