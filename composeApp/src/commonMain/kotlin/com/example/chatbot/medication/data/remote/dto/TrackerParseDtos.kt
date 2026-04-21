package com.example.chatbot.medication.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Inner `data` shapes for the four tracker intents the v2 prompt can
 * return. Mirrors the envelope pattern in [HealthParseEnvelope]: each
 * is a dedicated `@Serializable` with per-field defaults so a model
 * that truncates or drops a field still decodes, and the parser
 * layer (see `HealthParserRepository.decodePain` / `decodeStiffness`
 * / `decodeActivity` / `decodeSleep`) owns the "repair or fail"
 * decision rather than the DTO.
 *
 * ### Why separate DTOs per intent
 *
 * A single "TrackerParseData" with every field nullable would be
 * smaller on paper but would erase the per-intent field contracts
 * we actually care about (pain has `intensity`, sleep does not;
 * activity has `distanceKm`, stiffness does not). Keeping one DTO
 * per intent makes the parser branches self-documenting and ensures
 * the compiler flags a future schema drift.
 *
 * ### Default philosophy
 *
 * - String fields default to `""` so a parser that later wants to
 *   `.ifBlank { "…" }` gets the expected nullability.
 * - Enum-string fields default to the most neutral value so a
 *   malformed `type = "weird"` falls through to the mapper's
 *   catch-all without a `SerializationException`.
 * - Numeric fields default to `0` (or `1` for `sessions`) so
 *   missing values don't trip `coerceInputValues = true` into
 *   a null-for-non-nullable crash.
 */
@Serializable
internal data class PainParseData(
    val location: String = "",
    val type: String = "DULL",
    val intensity: Int = 5,
    val notes: String = "",
)

@Serializable
internal data class StiffnessParseData(
    val location: String = "",
    val movementAbility: String = "MODERATE_MOVEMENT",
    val notes: String = "",
)

@Serializable
internal data class ActivityParseData(
    val type: String = "RUN",
    val distanceKm: Double = 0.0,
    val durationMinutes: Int = 0,
    val sessions: Int = 1,
    val notes: String = "",
)

@Serializable
internal data class SleepParseData(
    val duration: String = "SEVEN_TO_EIGHT",
    val quality: String = "GOOD",
    val notes: String = "",
)
