package com.example.chatbot.medication.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Wire shape of the JSON the medication parser expects from Groq.
 *
 * Every field has a default on purpose: the model occasionally returns
 * a partial object (confused by a weird input, truncated by a
 * max-tokens cap) and we want deserialization to succeed so we can
 * inspect what came back instead of throwing. `error` is nullable
 * because the model returns `{"error": "NOT_MEDICATION"}` as a
 * separate shape — present only when the input is out-of-domain.
 *
 * The caller inspects [error] first; if non-null, nothing else
 * matters. Otherwise it walks [confidence] and [clarificationNeeded]
 * to decide which UI state to show.
 */
@Serializable
internal data class MedicationParseResponse(
    val medicationName: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val times: List<String> = emptyList(),
    val startDate: String = "",
    val endDate: String = "",
    val notes: String = "",
    val confidence: Double = 0.0,
    val clarificationNeeded: Boolean = false,
    val error: String? = null,
)
