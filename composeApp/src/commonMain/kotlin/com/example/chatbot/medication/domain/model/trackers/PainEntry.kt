package com.example.chatbot.medication.domain.model.trackers

import kotlin.time.Instant

/**
 * A single logged pain observation.
 *
 * Trackers are **logs, not reminders** — the architectural split that
 * keeps them out of the home timeline and in their own feed. Hence
 * [loggedAt] is an [Instant] stamped at the moment of capture rather
 * than a `LocalDate` + `LocalTime` pair that the scheduler would
 * reason over. The Tracker tab filters by "logs whose calendar date
 * equals today" via the repo's `observeAllOnDate`.
 *
 *  - [intensity] is an `Int` in 1..10; the UI uses a slider and the
 *    parser clamps out-of-range AI outputs.
 *  - [location] is free-text — "Lower back" / "Right knee" — with
 *    preset chip suggestions on the form. We don't ontologise body
 *    locations, the string is what the user said.
 *  - [type] is a closed enum (see [PainType]); [OTHER] is the escape
 *    hatch so the parser never refuses to classify a valid-but-novel
 *    sensation.
 */
data class PainEntry(
    val id: String,
    val location: String,
    val type: PainType,
    val intensity: Int,
    val notes: String = "",
    val loggedAt: Instant,
)
