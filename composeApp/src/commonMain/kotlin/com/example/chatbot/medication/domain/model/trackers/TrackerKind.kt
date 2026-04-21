package com.example.chatbot.medication.domain.model.trackers

/**
 * Discriminator for the four tracker entry types.
 *
 * Used whenever code needs to dispatch on "which kind of tracker"
 * without holding a payload — most notably the repo's
 * [com.example.chatbot.medication.domain.repository.TrackerRepository.delete]
 * call and the UI's bottom-nav/route wiring. The sealed
 * [TrackerEntry] hierarchy carries the payload when a payload is
 * needed; this enum carries just the label and palette.
 *
 * [label] is the user-facing name; [emoji] is the card-grid glyph on
 * the Tracker tab and the timeline-dot fallback on the log list.
 */
enum class TrackerKind(val label: String, val emoji: String) {
    PAIN("Pain", "\uD83E\uDE79"),
    STIFFNESS("Stiffness", "\uD83E\uDDB4"),
    ACTIVITY("Activity", "\uD83C\uDFC3"),
    SLEEP("Sleep", "\uD83D\uDECC"),
}
