package com.example.chatbot.medication.domain.model.trackers

import kotlin.time.Instant

/**
 * A single logged stiffness observation.
 *
 * Mirrors [PainEntry] structurally — free-text [location], closed-enum
 * [movementAbility], [Instant] timestamp, optional [notes] — so the
 * repo mappers, AI parser branches, and log list rows share the same
 * shape whenever they can.
 *
 * [movementAbility] is the clinical signal here (what can the user
 * actually do?); intensity is intentionally absent because stiffness
 * is typically self-reported by mobility limit, not a 1-10 score.
 */
data class StiffnessEntry(
    val id: String,
    val location: String,
    val movementAbility: MovementAbility,
    val notes: String = "",
    val loggedAt: Instant,
)
