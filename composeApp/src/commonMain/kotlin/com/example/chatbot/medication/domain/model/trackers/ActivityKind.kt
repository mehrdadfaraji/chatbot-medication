package com.example.chatbot.medication.domain.model.trackers

/**
 * The movement category logged for a run/walk session.
 *
 * Named `ActivityKind` rather than `ActivityType` to avoid a clash
 * with the existing [com.example.chatbot.medication.domain.model.AppointmentType]
 * and to keep the door open for future categories (`CYCLE`, `SWIM`)
 * without renaming at the call sites.
 *
 * [BOTH] covers the "interval run / walk" pattern many users follow —
 * instead of forcing two separate rows for one session, we keep a
 * single entry and render both glyphs.
 */
enum class ActivityKind(val label: String, val emoji: String) {
    RUN("Run", "\uD83C\uDFC3"),
    WALK("Walk", "\uD83D\uDEB6"),
    BOTH("Run & Walk", "\uD83C\uDFC3\uD83D\uDEB6"),
}
