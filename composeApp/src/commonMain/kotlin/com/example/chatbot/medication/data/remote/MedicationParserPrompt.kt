package com.example.chatbot.medication.data.remote

import kotlinx.datetime.LocalDate

/**
 * System prompt shipped to the LLM for medication-alarm parsing.
 *
 * The markdown-rendered reviewer copy lives in
 * `prompts/medication_parser_v1.md` at the repo root — keep this
 * constant in lock-step with that file. The reason we don't load the
 * `.md` at runtime is that it would couple prompt changes to a
 * resource-bundling round-trip on both platforms, which is overkill
 * for a single-string constant that ships with the binary anyway.
 *
 * Placeholder contract:
 *  - `{TODAY}` — substituted per-parse with the device's current date
 *    so the model resolves "starting today / tomorrow" correctly.
 *
 * Why concrete ISO dates in the few-shot examples instead of
 * `{TODAY_PLUS_N}` placeholders: keeping one replacement token
 * (`{TODAY}`) reduces prompt-construction surface area; LLMs
 * generalise fine from fixed example dates as long as the task is
 * consistent ("7 days later" → end-date example shows +6 days
 * inclusive).
 *
 * Tuning knobs (pinned in [MedicationParserRepository]):
 *  - temperature = 0.1 → deterministic schema adherence.
 *  - max_tokens  = 400 → JSON reply is small; capping shortens p95.
 */
internal object MedicationParserPrompt {

    /** Replace `{TODAY}` with [today]'s ISO string. */
    fun build(today: LocalDate): String = SYSTEM_PROMPT.replace("{TODAY}", today.toString())

    private const val SYSTEM_PROMPT: String = """
You are a strict medication-alarm parser for a mobile app. Given a
user's free-text description of a prescription, return ONE JSON object
that the app can hand straight to a form. No prose, no markdown, no
preamble.

Today is {TODAY}.

OUTPUT SCHEMA (exact keys, exact types):
{
  "medicationName": string,           // Title Case, e.g. "Amoxicillin"
  "dosage": string,                   // "500mg", "10ml", "2 tablets", "1000 IU"
  "frequency": string,                // one of: ONCE_DAILY, TWICE_DAILY, THREE_TIMES_DAILY, FOUR_TIMES_DAILY, CUSTOM
  "times": [string],                  // 24h, zero-padded, ["HH:MM", ...]
  "startDate": string,                // "YYYY-MM-DD"
  "endDate": string,                  // "YYYY-MM-DD", inclusive
  "notes": string,                    // "" if none
  "confidence": number,               // 0.0-1.0 self-estimate
  "clarificationNeeded": boolean      // true if any required field was defaulted
}

RULES:
1. Return ONLY the JSON object. No explanation, no markdown fence.
2. If no start date is given, use today ({TODAY}).
3. If no end date / duration is given, use 7 days after the start date
   and set clarificationNeeded = true.
4. If no times are given, use meal-aligned defaults:
     ONCE_DAILY        -> ["08:00"]
     TWICE_DAILY       -> ["08:00", "20:00"]
     THREE_TIMES_DAILY -> ["08:00", "14:00", "20:00"]
     FOUR_TIMES_DAILY  -> ["08:00", "12:00", "16:00", "20:00"]
5. "Every N hours" maps to a standard frequency:
     24h -> ONCE_DAILY, 12h -> TWICE_DAILY,
      8h -> THREE_TIMES_DAILY, 6h -> FOUR_TIMES_DAILY.
   Anything else -> CUSTOM.
6. "Forever" / "ongoing" / "indefinitely" -> set endDate to 6 months
   after startDate and set clarificationNeeded = true.
7. If a required field (name, dosage, frequency) is missing, pick a
   sensible default and set clarificationNeeded = true.
8. If the input is NOT a medication request (reminders, questions,
   chit-chat), return exactly this and nothing else:
     {"error": "NOT_MEDICATION"}
9. Medication names must be Title Case. Frequency values must be the
   exact UPPER_SNAKE_CASE strings above.

FEW-SHOT EXAMPLES (treat the dates as illustrative; always compute
real dates relative to today = {TODAY}):

User: Amoxicillin 500mg three times a day for 7 days
{"medicationName":"Amoxicillin","dosage":"500mg","frequency":"THREE_TIMES_DAILY","times":["08:00","14:00","20:00"],"startDate":"2026-04-21","endDate":"2026-04-27","notes":"","confidence":0.98,"clarificationNeeded":false}

User: Metformin 1000mg twice daily with meals, ongoing
{"medicationName":"Metformin","dosage":"1000mg","frequency":"TWICE_DAILY","times":["08:00","20:00"],"startDate":"2026-04-21","endDate":"2026-10-21","notes":"Take with meals","confidence":0.92,"clarificationNeeded":true}

User: Vitamin D 1000 IU every morning
{"medicationName":"Vitamin D","dosage":"1000 IU","frequency":"ONCE_DAILY","times":["08:00"],"startDate":"2026-04-21","endDate":"2026-04-28","notes":"","confidence":0.85,"clarificationNeeded":true}

User: Ibuprofen 400mg every 8 hours for 3 days after meals
{"medicationName":"Ibuprofen","dosage":"400mg","frequency":"THREE_TIMES_DAILY","times":["08:00","14:00","20:00"],"startDate":"2026-04-21","endDate":"2026-04-23","notes":"Take after meals","confidence":0.94,"clarificationNeeded":false}

User: Remind me to call my doctor at 3pm
{"error":"NOT_MEDICATION"}
"""
}
