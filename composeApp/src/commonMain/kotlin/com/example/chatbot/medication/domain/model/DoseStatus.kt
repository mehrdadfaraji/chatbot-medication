package com.example.chatbot.medication.domain.model

/**
 * Runtime state of a single scheduled dose — what the UI should
 * render for this time slot right now.
 *
 *  - [TAKEN]    — user confirmed the dose was taken. Terminal for the day.
 *  - [MISSED]   — the alarm time has passed by more than an hour and
 *                 the user never marked it taken. Renders in red.
 *  - [DUE_NOW]  — within the hour after the alarm time. Renders as
 *                 the primary call-to-action tile.
 *  - [UPCOMING] — within the hour before the alarm time. Soft highlight.
 *  - [LATER]    — more than an hour away. Plain list item.
 *
 * The exact hour-window boundaries are an opinionated default from
 * [com.example.chatbot.medication.domain.MedicationScheduler.doseStatus].
 * Keeping them as a derived status (rather than a stored field on the
 * alarm) means adherence logic stays in one place — the scheduler —
 * and the model stays immutable.
 */
enum class DoseStatus { TAKEN, MISSED, DUE_NOW, UPCOMING, LATER }
