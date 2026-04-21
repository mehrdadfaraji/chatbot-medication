package com.example.chatbot.medication.domain.model.trackers

import kotlin.time.Instant

/**
 * Unified, polymorphic view of a logged tracker observation.
 *
 * The four concrete entry types ([PainEntry], [StiffnessEntry],
 * [ActivityEntry], [SleepEntry]) are intentionally not a class
 * hierarchy — each is a narrow data class with only the fields its
 * domain cares about. But the Tracker tab needs a *single* "today's
 * log" feed that renders all four side-by-side in chronological
 * order, so we project them through this sealed wrapper when the
 * feed is the consumer.
 *
 * Two properties are hoisted onto the wrapper itself — [id] and
 * [loggedAt] — because the feed does two things uniformly across
 * every row type:
 *  - sort by [loggedAt] (newest first),
 *  - key list items by [id] for stable scroll position.
 *
 * Anything beyond that, the caller `when`-matches on the variant and
 * reads the underlying entry. Renderers stay single-responsibility;
 * the shared bookkeeping stays polymorphic.
 */
sealed interface TrackerEntry {
    val id: String
    val loggedAt: Instant
    val kind: TrackerKind

    data class Pain(val entry: PainEntry) : TrackerEntry {
        override val id: String = entry.id
        override val loggedAt: Instant = entry.loggedAt
        override val kind: TrackerKind = TrackerKind.PAIN
    }

    data class Stiffness(val entry: StiffnessEntry) : TrackerEntry {
        override val id: String = entry.id
        override val loggedAt: Instant = entry.loggedAt
        override val kind: TrackerKind = TrackerKind.STIFFNESS
    }

    data class Activity(val entry: ActivityEntry) : TrackerEntry {
        override val id: String = entry.id
        override val loggedAt: Instant = entry.loggedAt
        override val kind: TrackerKind = TrackerKind.ACTIVITY
    }

    data class Sleep(val entry: SleepEntry) : TrackerEntry {
        override val id: String = entry.id
        override val loggedAt: Instant = entry.loggedAt
        override val kind: TrackerKind = TrackerKind.SLEEP
    }
}
