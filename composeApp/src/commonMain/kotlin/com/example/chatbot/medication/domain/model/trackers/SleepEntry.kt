package com.example.chatbot.medication.domain.model.trackers

import kotlin.time.Instant

/**
 * A single logged sleep session ("last night I slept…").
 *
 * Both fields are coarse enums — users dramatically over-estimate
 * their precision when asked for exact minutes or a 0-100 quality
 * score, so we capture the qualitative signal that's actually useful
 * for trend-watching over time.
 *
 * [loggedAt] is the moment the user recorded the entry, not the
 * bedtime — the app doesn't need a sleep-window model in v1. If that
 * matters later, add a second field rather than overload `loggedAt`.
 */
data class SleepEntry(
    val id: String,
    val duration: SleepDuration,
    val quality: SleepQuality,
    val notes: String = "",
    val loggedAt: Instant,
)
