# Health-Assistant Parser — Test Results v2

Run against `llama-3.1-8b-instant` on Groq Cloud on 2026-04-21
(Tuesday) with `temperature = 0.1`, `max_tokens = 500`, and the
unified intent-classifier prompt pinned in
[`health_assistant_v1.md`](./health_assistant_v1.md). The app-side
values at the call-site are identical (see `HealthAssistantPrompt.kt`
+ `HealthParserRepository.kt`), so these responses are what the app
actually sees and decodes.

All dates were computed relative to today = `2026-04-21` (Tuesday).

v2 adds a first-pass intent classifier on top of v1's medication
schema — the model now decides `MEDICATION` / `APPOINTMENT` /
`UNKNOWN` *before* extracting fields. This batch is the smoke-test
sweep that proves the three-way intent branch works for the
hero inputs of each shape.

## Summary

| # | Input                                          | Expected intent | Actual intent | Outcome                                                   | Status |
|---|-----------------------------------------------|-----------------|---------------|----------------------------------------------------------|--------|
| 1 | `Dentist Friday 2:30pm at Smile Clinic`        | APPOINTMENT     | APPOINTMENT   | `AppointmentSuccess` (0.98) — date miss, see notes        | partial |
| 2 | `Amoxicillin 500mg 3x daily for 7 days`        | MEDICATION      | MEDICATION    | `MedicationSuccess` (0.98)                                | pass   |
| 3 | `Blood test tomorrow at City Lab 10am`         | APPOINTMENT     | APPOINTMENT   | `AppointmentSuccess` (0.95)                               | pass   |
| 4 | `Ibuprofen 400mg twice daily`                  | MEDICATION      | MEDICATION    | `MedicationSuccess` (0.98) — should be Clarification      | prompt smell |
| 5 | `remind me to buy groceries`                   | UNKNOWN         | UNKNOWN       | `NotHealthRelated`                                        | pass   |

**5/5 intent classifications correct.** Two nits worth flagging:

- Test 1 — model picked `2026-04-23` (Thursday) when asked for
  "Friday"; the correct next Friday is `2026-04-24`. Off-by-one on
  weekday arithmetic is a known weakness of `llama-3.1-8b-instant`
  and the reason we ship the `AppointmentAiBanner` + "Review &
  Save" header: the user always sees the resolved date before
  committing.
- Test 4 — no duration given, so per Rule 2 the end-date is
  defaulted to `start + 7 days` and `clarificationNeeded` should
  flip to `true`. The model gave the right end-date but missed
  the flag, so the app treats this as a high-confidence save
  rather than a review-prompt. Worth a prompt-v3 tweak ("if ANY
  field was defaulted, clarificationNeeded MUST be true").

Neither nit breaks the UX — the form is always human-reviewable —
but both are honest candidates for the follow-up prompt pass.

## Detailed results

### Test 1 — Appointment: weekday + location + time

**Input:** `Dentist Friday 2:30pm at Smile Clinic`

```json
{
  "intent": "APPOINTMENT",
  "confidence": 0.98,
  "clarificationNeeded": false,
  "data": {
    "type": "DENTIST",
    "title": "Dentist",
    "date": "2026-04-23",
    "time": "14:30",
    "location": "Smile Clinic",
    "provider": "",
    "notes": "",
    "reminderMinutesBefore": 30
  }
}
```

Intent, type, time, and location are all correct. `date` is off by
one day — "Friday" from Tuesday 2026-04-21 should be 2026-04-24, but
the model returned the preceding Thursday. The prompt's Rule 4 is
explicit about this case; the 8B model just doesn't count weekdays
reliably. Mitigation in the app: the review screen shows the parsed
date so the user catches the mistake before saving. Flagged for
prompt-v3 ("include the next 7 weekday anchors as literal dates in
the prompt" is the likely fix).

`title` of "Dentist" rather than "Dentist Appointment" is fine —
the type chip carries the visit-kind context already.

### Test 2 — Medication: canonical

**Input:** `Amoxicillin 500mg 3x daily for 7 days`

```json
{
  "intent": "MEDICATION",
  "confidence": 0.98,
  "clarificationNeeded": false,
  "data": {
    "medicationName": "Amoxicillin",
    "dosage": "500mg",
    "frequency": "THREE_TIMES_DAILY",
    "times": ["08:00", "14:00", "20:00"],
    "startDate": "2026-04-21",
    "endDate": "2026-04-28",
    "notes": ""
  }
}
```

Hero medication demo. The "3x" shorthand maps to
`THREE_TIMES_DAILY`, meal-aligned default times are picked, and the
7-day window resolves to `start + 7` per Rule 2. Drops straight into
the green `ParsedAlarmCard` with no clarification banner.

### Test 3 — Appointment: "tomorrow" + location

**Input:** `Blood test tomorrow at City Lab 10am`

```json
{
  "intent": "APPOINTMENT",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "type": "LAB_TEST",
    "title": "Blood Test",
    "date": "2026-04-22",
    "time": "10:00",
    "location": "City Lab",
    "provider": "",
    "notes": "",
    "reminderMinutesBefore": 30
  }
}
```

Relative-date arithmetic works when it's a single-token offset —
"tomorrow" resolves cleanly to `anchor + 1` regardless of weekday,
so we don't see the Test 1 issue here. Type classification picks
the dedicated `LAB_TEST` chip rather than falling back to `CUSTOM`.

### Test 4 — Medication: no duration

**Input:** `Ibuprofen 400mg twice daily`

```json
{
  "intent": "MEDICATION",
  "confidence": 0.98,
  "clarificationNeeded": false,
  "data": {
    "medicationName": "Ibuprofen",
    "dosage": "400mg",
    "frequency": "TWICE_DAILY",
    "times": ["08:00", "20:00"],
    "startDate": "2026-04-21",
    "endDate": "2026-04-28",
    "notes": ""
  }
}
```

Intent, name, dosage, frequency, and default times are all correct.
The end-date follows Rule 2's `start + 7 days` default for
unspecified durations — but Rule 2 *also* mandates
`clarificationNeeded = true` whenever that default kicks in, and
the model missed that. The resulting card saves as
`MedicationSuccess` with a green "Parsed successfully" header when
a cautious "Review & Save" would be the more honest UX. Candidate
for a dedicated clarification rule in prompt v3.

### Test 5 — Unknown: non-health calendar item

**Input:** `remind me to buy groceries`

```json
{ "intent": "UNKNOWN" }
```

The explicit rejection shape for non-health inputs. Drops straight
through `HealthParserRepository.decode()` to
`ParseResult.NotHealthRelated`; the AI screen posts the "try
something like…" nudge and never shows a card. Exactly the Test 8
outcome from the v1 run, now with the cleaner unified envelope.

## Shape comparison with v1

| Aspect                        | v1                                   | v2                                                                            |
|-------------------------------|--------------------------------------|-------------------------------------------------------------------------------|
| Envelope                      | Flat medication JSON                 | `{intent, confidence, clarificationNeeded, data}` + inner per-intent schema   |
| Rejection                     | `{"error": "NOT_MEDICATION"}`        | `{"intent": "UNKNOWN"}`                                                       |
| Schemas                       | 1 (medication)                       | 2 (medication, appointment)                                                   |
| `max_tokens`                  | 400                                  | 500 (appointment payload is ~30% larger)                                      |
| Failure paths                 | `NotMedication` / `ParseError` / `NetworkError` | `NotHealthRelated` / `ParseError` / `NetworkError` (unchanged semantics) |
| Confidence threshold          | 0.80 → flips to clarification        | 0.80 (same); now applies to both intents                                      |

## Next steps

- **prompt-v3**: tighten Rule 2 so `clarificationNeeded = true` is
  mandatory whenever *any* field was defaulted (fixes Test 4).
- **prompt-v3**: embed the next 7 weekday → ISO-date pairs in the
  prompt preamble so the model can look up "Friday" instead of
  counting (fixes Test 1).
- Broaden the test matrix: lowercase inputs, "next Friday" vs.
  "this Friday", reminder-offset phrasing, ambiguous
  medication-vs-appointment ("doctor said take aspirin Monday"), and
  a deliberate jailbreak attempt.
