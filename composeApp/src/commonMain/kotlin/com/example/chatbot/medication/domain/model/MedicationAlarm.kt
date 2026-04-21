package com.example.chatbot.medication.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * A single scheduled medication course. The whole domain revolves
 * around this type — validation, scheduling, persistence, and the
 * eventual AI-parsed creation path all produce or consume it.
 *
 * ### Design choices worth calling out
 *
 *  - **[dosage] is a String**, not a Float. Real dosages are
 *    "500 mg", "10 ml", "2 drops", "1 tablet", "half a tablet", "2
 *    puffs". Forcing a numeric type loses all of that nuance and
 *    would push unit-parsing into the domain for no gain — the AI
 *    parser will emit this field as a string as well.
 *  - **[times] is stored, not derived** from [frequency]. The
 *    scheduler seeds a default list off the enum (see
 *    [com.example.chatbot.medication.domain.MedicationScheduler.defaultTimesFor])
 *    but the user can override it, and once the alarm is saved, the
 *    stored [times] is the source of truth. This way the alarm "knows"
 *    exactly when it fires without having to re-derive on every read.
 *  - **[endDate] is inclusive**. A 7-day course starting 2026-04-21
 *    ends on 2026-04-27, not 2026-04-28 — matches how a human would
 *    describe it and is what the scheduler's day-count math expects.
 *  - **[isActive] enables soft delete**. Removing an alarm from the UI
 *    shouldn't nuke adherence history; flipping this flag hides it
 *    from today's list while keeping past dose records queryable.
 *  - **[id] is a UUID string**. Generated at creation, stable for the
 *    alarm's lifetime — this is the key persistence layers and
 *    notification schedulers index by.
 */
data class MedicationAlarm(
    val id: String,
    val medicationName: String,
    val dosage: String,
    val frequency: Frequency,
    val times: List<LocalTime>,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val notes: String = "",
    val isActive: Boolean = true,
)
