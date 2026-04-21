package com.example.chatbot.medication.domain.model.trackers

/**
 * How freely a stiff joint / area can move, graded on a three-step
 * scale. Three levels is deliberate — a five-point Likert is more
 * precision than users self-report reliably, but a binary
 * "stiff/not stiff" loses the clinically useful middle ground.
 *
 * [label] is the chip-row copy; [emoji] is the status glyph used by
 * the log item dot and the parsed card header.
 */
enum class MovementAbility(val label: String, val emoji: String) {
    NO_MOVEMENT("No movement", "\uD83D\uDEAB"),
    LITTLE_MOVEMENT("Little movement", "\u26A0\uFE0F"),
    MODERATE_MOVEMENT("Moderate movement", "\uD83D\uDFE1"),
}
