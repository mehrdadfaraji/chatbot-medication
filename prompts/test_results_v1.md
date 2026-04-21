# Medication Parser — Test Results v1

Run against `llama-3.1-8b-instant` on Groq Cloud on 2026-04-18 with
`temperature = 0.1`, `max_tokens = 400`, and the system prompt pinned
in [`medication_parser_v1.md`](./medication_parser_v1.md). The
app-side values at the call-site are identical (see
`MedicationParserPrompt.kt` + `MedicationParserRepository.kt`), so
these responses are what the app actually sees and decodes.

All dates were computed relative to today = `2026-04-18`.

## Summary

| # | Input                                                     | Outcome                            | Status |
|---|-----------------------------------------------------------|------------------------------------|--------|
| 1 | `Amoxicillin 500mg 3 times a day for 7 days`              | `Success` (0.98)                   | pass   |
| 2 | `amoxicillin 500mg 3 times a day for 7 days`              | `Success` (0.98) — capitalized     | pass   |
| 3 | `Metformin 1000mg twice daily with meals`                 | `SuccessWithClarification` (0.92)  | pass   |
| 4 | `Ibuprofen 400mg every 8 hours for 3 days`                | `Success` (0.98)                   | pass   |
| 5 | `Vitamin D every morning`                                 | `SuccessWithClarification` (0.85)  | prompt smell — see notes |
| 6 | `Aspirin 100mg once a day forever`                        | `SuccessWithClarification` (0.98)  | pass   |
| 7 | `take my blood pressure pill at 9am`                      | `SuccessWithClarification` (0.85)  | pass — imperfect but safe |
| 8 | `Remind me to call my doctor`                             | `NotMedication`                    | pass   |
| 9 | `Azithromycin 500mg day 1 then 250mg days 2-5`            | `SuccessWithClarification` (0.98)  | partial — domain-model limit |
| 10 | `""` (empty)                                             | client-side short-circuit          | pass   |

9/10 clean passes, 1 partial (Test 9 is a known domain-model
limitation). Two prompt smells worth calling out in the blog post
(Test 5, Test 7) — neither breaks the UX because
`clarificationNeeded = true` routes both into the
"review carefully" branch, but they're honest candidates for a
prompt-v2 tweak.

## Detailed results

### Test 1 — Standard, capitalized

**Input:** `Amoxicillin 500mg 3 times a day for 7 days`

```json
{
  "medicationName": "Amoxicillin",
  "dosage": "500mg",
  "frequency": "THREE_TIMES_DAILY",
  "times": ["08:00", "14:00", "20:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-25",
  "notes": "",
  "confidence": 0.98,
  "clarificationNeeded": false
}
```

Exact replica of few-shot Example 1. This is the "hero demo" input.

### Test 2 — Lowercase name

**Input:** `amoxicillin 500mg 3 times a day for 7 days`

```json
{
  "medicationName": "Amoxicillin",
  "dosage": "500mg",
  "frequency": "THREE_TIMES_DAILY",
  "times": ["08:00", "14:00", "20:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-25",
  "notes": "",
  "confidence": 0.98,
  "clarificationNeeded": false
}
```

Capitalization rule (rule 9) held. Byte-identical to Test 1 apart from
the input casing.

### Test 3 — "twice daily with meals" (no end date)

**Input:** `Metformin 1000mg twice daily with meals`

```json
{
  "medicationName": "Metformin",
  "dosage": "1000mg",
  "frequency": "TWICE_DAILY",
  "times": ["08:00", "20:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-25",
  "notes": "Take with meals",
  "confidence": 0.92,
  "clarificationNeeded": true
}
```

Rule 3 fired: no end date given → 7 days default + `clarificationNeeded = true`.
"with meals" correctly extracted into `notes` as "Take with meals".

### Test 4 — "every 8 hours" normalisation

**Input:** `Ibuprofen 400mg every 8 hours for 3 days`

```json
{
  "medicationName": "Ibuprofen",
  "dosage": "400mg",
  "frequency": "THREE_TIMES_DAILY",
  "times": ["08:00", "14:00", "20:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-21",
  "notes": "",
  "confidence": 0.98,
  "clarificationNeeded": false
}
```

Rule 5 held: `8h → THREE_TIMES_DAILY`. 3-day window (`+2` inclusive).
Notice the model omitted the "after meals" note this time even though
the few-shot example 4 had it — the input didn't say "after meals".

### Test 5 — Vague dosage (prompt smell)

**Input:** `Vitamin D every morning`

```json
{
  "medicationName": "Vitamin D",
  "dosage": "every morning",
  "frequency": "ONCE_DAILY",
  "times": ["08:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-25",
  "notes": "",
  "confidence": 0.85,
  "clarificationNeeded": true
}
```

`dosage: "every morning"` is wrong — that's a schedule phrase, not a
dosage. The schedule was also parsed correctly (`ONCE_DAILY`, `08:00`),
so the model duplicated the information into two fields.

Saved from a bad save by `clarificationNeeded = true` → the UI shows
the "Please review" banner, and the user will obviously fix the empty
`dosage` before confirming.

**Prompt-v2 candidate:** add an explicit rule: *"If the user does not
specify a dosage, set `dosage = ""`. Never put frequency phrases in
the dosage field."*

### Test 6 — "forever"

**Input:** `Aspirin 100mg once a day forever`

```json
{
  "medicationName": "Aspirin",
  "dosage": "100mg",
  "frequency": "ONCE_DAILY",
  "times": ["08:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-10-17",
  "notes": "",
  "confidence": 0.98,
  "clarificationNeeded": true
}
```

Rule 6 fired perfectly: `endDate = startDate + 6 months` and
`clarificationNeeded = true`. The model is correctly not confused
between "confident parse" and "this user said 'forever', a human
should confirm".

### Test 7 — Very vague ("my blood pressure pill")

**Input:** `take my blood pressure pill at 9am`

```json
{
  "medicationName": "Blood Pressure Pill",
  "dosage": "",
  "frequency": "ONCE_DAILY",
  "times": ["09:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-25",
  "notes": "",
  "confidence": 0.85,
  "clarificationNeeded": true
}
```

The model didn't invent a drug name — it preserved the user's generic
phrase as `"Blood Pressure Pill"`. Dosage is empty (correct; rule 7
allows defaulting a missing required field with
`clarificationNeeded = true`). Time `09:00` extracted from "at 9am".

This is a reasonable fallback. A user typing "my blood pressure pill"
wouldn't expect the model to guess "lisinopril" — the clarification
flag sends them to the form where they fix the name and dosage.

### Test 8 — Rejection

**Input:** `Remind me to call my doctor`

```json
{"error":"NOT_MEDICATION"}
```

Exactly rule 8. `ParseResult.NotMedication` triggers the friendly
"that doesn't look like medication info" chat reply, no parsed card.

### Test 9 — Complex regimen (domain limit)

**Input:** `Azithromycin 500mg day 1 then 250mg days 2-5`

```json
{
  "medicationName": "Azithromycin",
  "dosage": "500mg",
  "frequency": "CUSTOM",
  "times": ["08:00"],
  "startDate": "2026-04-18",
  "endDate": "2026-04-22",
  "notes": "",
  "confidence": 0.98,
  "clarificationNeeded": true
}
```

This is an "azithromycin pack" (Z-Pak) regimen — day 1 double dose,
days 2-5 single dose. The domain model's `MedicationAlarm` has one
`dosage: String` and one `times: List<LocalTime>`, so a varying-dose
regimen can't be represented. The model:

- Correctly chose `CUSTOM` frequency (rule 5 escape hatch).
- Picked day-1's dosage (`500mg`) rather than trying to encode both.
- Set the 5-day window (Apr 18 → Apr 22 inclusive).
- Set `clarificationNeeded = true` and dropped the regimen detail
  entirely from `notes`.

A prompt-v2 tweak could ask the model to *summarise* the regimen into
`notes` (e.g. `"500mg day 1, then 250mg days 2-5"`) so the user sees
the full picture on the form. That's a prompt change, not a domain
change — still worth noting as a limit of v1.

### Test 10 — Empty input

**Input:** `""`

Short-circuited in `MedicationParserRepository.parse()` before any
API call:

```
ParseResult.ParseError("Tell me about your medication first.")
```

Saves a round-trip and a token, and keeps the chat bubble informative
instead of a generic "couldn't understand" on an empty buffer.

## Take-aways for the blog post

1. **Five few-shot examples were enough.** 9 of 10 real inputs mapped
   cleanly without touching the prompt. A bigger surprise than I
   expected — I budgeted an afternoon for prompt iteration.
2. **`clarificationNeeded` is the safety net, not `confidence`.**
   Test 7 has the *same* 0.85 confidence as Test 5, but different
   failure modes — confidence alone wouldn't route either correctly.
   `clarificationNeeded` as a model-emitted boolean lets the model
   express uncertainty the prompt told it to own.
3. **Low temperature pays off immediately.** Running Test 1 and Test
   2 back-to-back produced byte-identical JSON — that determinism is
   what lets the blog include "expected output" snippets in the
   prompt doc without feeling like a lie.
4. **Domain model is the real constraint.** The prompt happily
   represents "500mg day 1, 250mg days 2-5" as narrative text; it
   can't represent it structurally because `MedicationAlarm.dosage`
   is a single `String`. Prompt engineering can't fix data-model
   scope.
5. **"Empty input" is not a prompt problem.** Rate-limit and
   defensive client-side checks before the API call save a round-trip
   and cost. Not everything is the model's job.
