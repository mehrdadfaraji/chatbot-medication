package com.example.chatbot.medication.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * A single appointment the user wants to be reminded about.
 *
 * Lives next to [MedicationAlarm] in the domain layer so the two
 * first-class reminder types evolve together; the unified home feed
 * projects both through the [com.example.chatbot.medication.ui.home.ScheduleItem]
 * UI model.
 *
 * ### Field choices
 *
 *  - [id] — UUID string, generated at creation (see
 *    [com.example.chatbot.medication.ui.format.generateUuid]).
 *  - [title] — the user-facing label ("Annual Checkup"). Kept
 *    separate from [type] because two dentist appointments can be
 *    distinguished by title even when they share a type.
 *  - [date] / [time] — split fields so the scheduler and validator
 *    can reason about "is this in the past?" without a combined
 *    `Instant` that would need timezone plumbing.
 *  - [provider] — free-form string ("Dr. Sarah"); the LLM parses
 *    names into it verbatim. Optional.
 *  - [location] — free-form too; we don't try to geocode.
 *  - [reminderMinutesBefore] — minutes before the appointment to
 *    fire the reminder. `Int` rather than an enum so "an hour
 *    before" (60) and "the day before" (1440) and any future odd
 *    value parses cleanly; the UI offers four canonical chips
 *    (15 / 30 / 60 / 1440) as a convenience, but the domain isn't
 *    locked to those.
 */
data class Appointment(
    val id: String,
    val type: AppointmentType,
    val title: String,
    val date: LocalDate,
    val time: LocalTime,
    val location: String = "",
    val provider: String = "",
    val notes: String = "",
    val reminderMinutesBefore: Int = 30,
)
