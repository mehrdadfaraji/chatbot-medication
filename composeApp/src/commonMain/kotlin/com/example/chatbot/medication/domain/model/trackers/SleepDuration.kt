package com.example.chatbot.medication.domain.model.trackers

/**
 * Coarse-grained sleep-duration bucket.
 *
 * Intentionally bucketed (five bands) rather than a free `Int` field
 * because users underestimate sleep precision even when asked — "I
 * slept around 7ish" snaps to [SEVEN_TO_EIGHT] cleanly, and the AI
 * parser maps natural phrases ("not much", "all night") to the same
 * buckets without over-committing to a value it couldn't know.
 */
enum class SleepDuration(val label: String) {
    LESS_THAN_4("Less than 4h"),
    FOUR_TO_FIVE("4\u20135 hours"),
    FIVE_TO_SIX("5\u20136 hours"),
    SEVEN_TO_EIGHT("7\u20138 hours"),
    NINE_TO_TEN("9\u201310 hours"),
    MORE_THAN_10("More than 10h"),
}
