package com.example.chatbot.medication.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Outer envelope returned by the unified health-assistant parser.
 *
 * The [intent] string selects which inner schema [data] follows.
 * `data` is kept as a raw [JsonElement] on purpose: a single
 * `@Serializable` data class with every possible inner field would
 * require nullables everywhere and a lossy round-trip; decoding into
 * the right concrete DTO only after we've inspected [intent] keeps
 * each inner shape tight and self-validating.
 *
 * Every field has a default so partial/truncated responses decode
 * successfully — the parser can then inspect what actually arrived
 * and decide how to recover.
 */
@Serializable
internal data class HealthParseEnvelope(
    val intent: String = "UNKNOWN",
    val confidence: Double = 0.0,
    val clarificationNeeded: Boolean = false,
    val data: JsonElement? = null,
    val error: String? = null,
)

/**
 * Inner shape when [HealthParseEnvelope.intent] == "MEDICATION".
 *
 * Identical field set to v1's `MedicationParseResponse` minus the
 * envelope-level fields (confidence/clarificationNeeded/error), which
 * now live on [HealthParseEnvelope]. Defaults remain so truncated
 * JSON still decodes.
 */
@Serializable
internal data class MedicationParseData(
    val medicationName: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val times: List<String> = emptyList(),
    val startDate: String = "",
    val endDate: String = "",
    val notes: String = "",
)

/**
 * Inner shape when [HealthParseEnvelope.intent] == "APPOINTMENT".
 *
 * [reminderMinutesBefore] is an [Int] rather than an enum because
 * the prompt allows any sensible value ("half an hour before" = 30,
 * "a week before" = 10080); the picker UI offers canonical chips
 * (15/30/60/1440) and any other value round-trips as-is.
 */
@Serializable
internal data class AppointmentParseData(
    val type: String = "CUSTOM",
    val title: String = "",
    val date: String = "",
    val time: String = "",
    val location: String = "",
    val provider: String = "",
    val notes: String = "",
    val reminderMinutesBefore: Int = 30,
)
