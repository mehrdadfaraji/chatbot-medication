package com.example.chatbot.medication.domain.model.trackers

/**
 * Self-reported sleep quality on a five-step emoji scale.
 *
 * Five options hit the sweet spot between "too many choices to pick
 * quickly" and "too few to capture a meaningful trend over time".
 * The emoji is the primary affordance on the selector — the label
 * exists for accessibility and the parsed card's row.
 */
enum class SleepQuality(val label: String, val emoji: String) {
    VERY_POOR("Very poor", "\uD83D\uDE2B"),
    POOR("Poor", "\uD83D\uDE15"),
    OK("OK", "\uD83D\uDE10"),
    GOOD("Good", "\uD83D\uDE42"),
    PERFECT("Perfect", "\uD83D\uDE04"),
}
