package com.example.chatbot.medication.domain.model.trackers

import kotlin.time.Instant

/**
 * A single logged walk / run / combined session.
 *
 * Numeric-heavy — all three of [distanceKm], [durationMinutes], and
 * [sessions] are user-editable on the form and parseable by the AI
 * ("ran 5km in 30 minutes, 2 laps"). We store distance in kilometres
 * rather than metres because the UI renders km with one decimal and
 * the parser emits km directly; a metre-granularity store would just
 * round-trip back to km every time.
 *
 * [sessions] defaults to 1 — the common case is "I did this once" —
 * and the form surfaces a stepper for users who do multiple rounds
 * in a day.
 */
data class ActivityEntry(
    val id: String,
    val kind: ActivityKind,
    val distanceKm: Double,
    val durationMinutes: Int,
    val sessions: Int = 1,
    val notes: String = "",
    val loggedAt: Instant,
)
