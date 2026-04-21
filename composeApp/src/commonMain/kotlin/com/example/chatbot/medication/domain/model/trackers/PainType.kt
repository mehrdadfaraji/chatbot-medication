package com.example.chatbot.medication.domain.model.trackers

/**
 * The sensation category of a logged pain entry.
 *
 * Closed vocabulary for the same reason [com.example.chatbot.medication.domain.model.AppointmentType]
 * is: the AI parser picks one of these names verbatim, which keeps
 * `valueOf` safe and the UI chip row finite. When a user's description
 * doesn't fit any category cleanly ("tingling", "electric"), the
 * parser is nudged toward `OTHER` in the system prompt so we never
 * drop data on the floor.
 *
 * [label] is the human string the chip row renders; [emoji] is the
 * dot-glyph the log item and the parsed card share so the same
 * colour + glyph pair identifies a pain row everywhere in the app.
 */
enum class PainType(val label: String, val emoji: String) {
    SHARP("Sharp", "\u26A1"),
    DULL("Dull", "\uD83D\uDFE3"),
    BURNING("Burning", "\uD83D\uDD25"),
    THROBBING("Throbbing", "\uD83D\uDC93"),
    STABBING("Stabbing", "\uD83D\uDDE1\uFE0F"),
    CRAMPING("Cramping", "\uD83D\uDCA2"),
    OTHER("Other", "\u2753"),
}
