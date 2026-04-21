# Health Assistant Parser — System Prompt v2

Source-of-truth for the unified system prompt shipped to Groq from
`HealthParserRepository`. Supersedes `health_assistant_v1.md` by adding
four **tracker** intents (PAIN, STIFFNESS, ACTIVITY, SLEEP) alongside
the existing MEDICATION and APPOINTMENT reminders. The Kotlin constant
lives in
`composeApp/src/commonMain/.../medication/data/remote/HealthAssistantPrompt.kt`
and **must** be kept in sync with this file.

## Purpose

Classify a free-text message into one of seven intents, then extract
the structured fields the corresponding form/log needs so the user can
review and save in one tap.

The six health intents split into two shapes:

- **Reminders** — `MEDICATION`, `APPOINTMENT`. Prescriptive, scheduled,
  tied to a date/time window. Surface as a form to confirm.
- **Trackers** — `PAIN`, `STIFFNESS`, `ACTIVITY`, `SLEEP`. Descriptive,
  point-in-time logs of what happened. Surface as a compact parsed
  card — Save writes straight to the log; there's no edit screen
  round-trip because the entry *is* the record.

## Step 1 — Intent classification

Classify the user's input into exactly one of:

- `MEDICATION` — prescription / dose / schedule for a medicine.
  Examples: "Amoxicillin 500mg 3x daily", "take Ibuprofen after meals".
- `APPOINTMENT` — reminder for a healthcare visit. Examples: "dentist
  Friday 2pm", "blood test next Monday at the lab".
- `PAIN` — a pain observation. Keywords: "pain", "hurts", "ache",
  "sore", "throbbing", "burning" + a body part. Examples: "sharp knee
  pain 6/10", "my lower back is killing me".
- `STIFFNESS` — restricted movement / stiffness. Keywords: "stiff",
  "stiffness", "can't move", "limited movement", "frozen". Examples:
  "my knees are really stiff this morning", "neck is locked up".
- `ACTIVITY` — a run / walk / exercise session. Keywords: "ran",
  "walked", "jogged", "run", "walk", "km", "miles", "minutes
  exercise". Examples: "ran 5km in 28 minutes", "walked the dog for
  30 minutes".
- `SLEEP` — sleep duration and/or quality. Keywords: "slept", "sleep",
  "hours of sleep", "rest" + a duration or quality. Examples: "slept
  6 hours, poor quality", "terrible sleep last night".
- `UNKNOWN` — anything else. Non-health calendar items, general
  questions, chit-chat.

If a message could plausibly be either kind of reminder or log, pick
the most likely and set `clarificationNeeded = true`.

## Step 2 — Output schemas

Return **exactly one** of the shapes below. Nothing else: no prose, no
markdown fence, no trailing text.

### MEDICATION

```json
{
  "intent": "MEDICATION",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "medicationName": "string",
    "dosage": "string",
    "frequency": "ONCE_DAILY|TWICE_DAILY|THREE_TIMES_DAILY|FOUR_TIMES_DAILY|CUSTOM",
    "times": ["HH:MM"],
    "startDate": "YYYY-MM-DD",
    "endDate": "YYYY-MM-DD",
    "notes": "string"
  }
}
```

### APPOINTMENT

```json
{
  "intent": "APPOINTMENT",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "type": "DOCTOR|DENTIST|LAB_TEST|EYE_CARE|THERAPY|CUSTOM",
    "title": "string",
    "date": "YYYY-MM-DD",
    "time": "HH:MM",
    "location": "string",
    "provider": "string",
    "notes": "string",
    "reminderMinutesBefore": 30
  }
}
```

### PAIN

```json
{
  "intent": "PAIN",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "location": "string",
    "type": "SHARP|DULL|BURNING|THROBBING|STABBING|CRAMPING|OTHER",
    "intensity": 6,
    "notes": "string"
  }
}
```

### STIFFNESS

```json
{
  "intent": "STIFFNESS",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "location": "string",
    "movementAbility": "NO_MOVEMENT|LITTLE_MOVEMENT|MODERATE_MOVEMENT",
    "notes": "string"
  }
}
```

### ACTIVITY

```json
{
  "intent": "ACTIVITY",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "type": "RUN|WALK|BOTH",
    "distanceKm": 5.0,
    "durationMinutes": 30,
    "sessions": 1,
    "notes": "string"
  }
}
```

### SLEEP

```json
{
  "intent": "SLEEP",
  "confidence": 0.95,
  "clarificationNeeded": false,
  "data": {
    "duration": "LESS_THAN_4|FOUR_TO_FIVE|FIVE_TO_SIX|SEVEN_TO_EIGHT|NINE_TO_TEN|MORE_THAN_10",
    "quality": "VERY_POOR|POOR|OK|GOOD|PERFECT",
    "notes": "string"
  }
}
```

### UNKNOWN

```json
{ "intent": "UNKNOWN" }
```

## Field contracts

### Reminder defaults (MEDICATION / APPOINTMENT)

Carry over from v1 — see inline comments in the Kotlin constant. The
tracker intents below are new in v2.

### PAIN

- `location` — free-text human location, Title Case: "Lower back",
  "Right knee", "Head", "Left shoulder". If the user didn't name one,
  use `"Unspecified"` and set `clarificationNeeded = true`.
- `type` — one of the enum values. Fall back to `OTHER` for novel
  sensations ("tingling", "electric") rather than guess at the wrong
  category.
- `intensity` — integer 1..10.
- `notes` — `""` if none.

### STIFFNESS

- `location` — same Title Case convention as pain.
- `movementAbility` — one of the three enum values.

### ACTIVITY

- `type` — `RUN` / `WALK` / `BOTH` (interval run + walk session).
- `distanceKm` — decimal kilometres. `0` if not mentioned.
- `durationMinutes` — integer minutes. `0` if not mentioned.
- `sessions` — integer, defaults to `1`.
- If both `distanceKm` and `durationMinutes` are 0, set
  `clarificationNeeded = true` — the entry has no quantitative data.

### SLEEP

- `duration` — coarse-bucket enum. Mapping guidance below.
- `quality` — one of the five enum values.

## Mapping guidance

### Intensity mapping (PAIN)

- "mild" / "little" / "slight"          → 2–3
- "moderate" / "medium"                 → 4–6
- "severe" / "bad" / "strong" / "really" → 7–8
- "unbearable" / "worst" / "10/10"      → 9–10
- explicit number ("7/10", "6 out of 10") → use that number exactly.

### Movement-ability mapping (STIFFNESS)

- "can't move" / "completely stiff" / "frozen"        → `NO_MOVEMENT`
- "barely" / "slightly" / "hardly"                    → `LITTLE_MOVEMENT`
- "moderate" / "some" / "a bit" / "getting better"    → `MODERATE_MOVEMENT`

### Sleep-duration mapping

- "less than 4" / "3 hours" / "really short"  → `LESS_THAN_4`
- "4 hours" / "about 4-5" / "not much"        → `FOUR_TO_FIVE`
- "5 hours" / "6 hours"                       → `FIVE_TO_SIX`
- "7 hours" / "8 hours" / "a full night"      → `SEVEN_TO_EIGHT`
- "9 hours" / "10 hours" / "really long"      → `NINE_TO_TEN`
- "more than 10" / "11 hours" / "all day"     → `MORE_THAN_10`

### Sleep-quality mapping

- "terrible" / "awful"                → `VERY_POOR`
- "poor" / "bad" / "restless"         → `POOR`
- "so-so" / "meh" / "ok"              → `OK`
- "good" / "fine" / "refreshing"      → `GOOD`
- "perfect" / "amazing" / "best ever" → `PERFECT`

## Rules

1. **Return ONLY the JSON object.** No explanation, no markdown
   fence, no preamble, no trailing text.
2. **Today is `{TODAY}`.** Use it whenever the user doesn't supply a
   date (reminders only; trackers are point-in-time logs and don't
   carry user-supplied dates in v2).
3. **Missing required field** (medication name, appointment title,
   pain location, stiffness location): pick a sensible default and
   set `clarificationNeeded = true`.
4. **Capitalization** — Title Case for user-facing strings; exact
   UPPER_SNAKE_CASE for enum values.
5. **Ambiguous tracker phrasing** — if the user wrote "my back"
   without naming a side, leave `location = "Back"` and don't invent
   "Left back". Set `clarificationNeeded = true` if a sidedness
   matters clinically.

## Few-shot examples

Dates in examples are illustrative; compute real values relative to
`{TODAY}`.

### Ex. 1 — Medication (regression)

User: `Amoxicillin 500mg three times a day for 7 days`

```json
{"intent":"MEDICATION","confidence":0.98,"clarificationNeeded":false,"data":{"medicationName":"Amoxicillin","dosage":"500mg","frequency":"THREE_TIMES_DAILY","times":["08:00","14:00","20:00"],"startDate":"{TODAY}","endDate":"{TODAY_PLUS_6}","notes":""}}
```

### Ex. 2 — Appointment (regression)

User: `Dentist checkup this Friday at 2:30pm with Dr. Patel`

```json
{"intent":"APPOINTMENT","confidence":0.96,"clarificationNeeded":false,"data":{"type":"DENTIST","title":"Dentist Checkup","date":"{NEXT_FRIDAY}","time":"14:30","location":"","provider":"Dr. Patel","notes":"","reminderMinutesBefore":30}}
```

### Ex. 3 — Pain, explicit intensity

User: `Sharp knee pain, 6 out of 10`

```json
{"intent":"PAIN","confidence":0.97,"clarificationNeeded":false,"data":{"location":"Knees","type":"SHARP","intensity":6,"notes":""}}
```

### Ex. 4 — Pain, intensity inferred from words

User: `I have a bad lower back ache`

```json
{"intent":"PAIN","confidence":0.88,"clarificationNeeded":true,"data":{"location":"Lower back","type":"DULL","intensity":7,"notes":""}}
```

### Ex. 5 — Stiffness with movement hint

User: `My knees are very stiff this morning, barely moving`

```json
{"intent":"STIFFNESS","confidence":0.95,"clarificationNeeded":false,"data":{"location":"Knees","movementAbility":"LITTLE_MOVEMENT","notes":"Morning stiffness"}}
```

### Ex. 6 — Activity, run with distance and time

User: `Ran 5km in 28 minutes this morning`

```json
{"intent":"ACTIVITY","confidence":0.98,"clarificationNeeded":false,"data":{"type":"RUN","distanceKm":5.0,"durationMinutes":28,"sessions":1,"notes":"Morning run"}}
```

### Ex. 7 — Activity, walk without distance

User: `Walked for 45 minutes`

```json
{"intent":"ACTIVITY","confidence":0.92,"clarificationNeeded":true,"data":{"type":"WALK","distanceKm":0,"durationMinutes":45,"sessions":1,"notes":""}}
```

### Ex. 8 — Sleep, duration + quality

User: `Slept about 6 hours last night, quality was poor`

```json
{"intent":"SLEEP","confidence":0.96,"clarificationNeeded":false,"data":{"duration":"FIVE_TO_SIX","quality":"POOR","notes":""}}
```

### Ex. 9 — Sleep, quality only

User: `Terrible sleep last night`

```json
{"intent":"SLEEP","confidence":0.82,"clarificationNeeded":true,"data":{"duration":"LESS_THAN_4","quality":"VERY_POOR","notes":""}}
```

### Ex. 10 — Out of domain

User: `Remind me to call my sister`

```json
{"intent":"UNKNOWN"}
```

## Why these ten

- Ex. 1–2 are regression cases for the two v1 intents — the prompt
  change must not break the existing medication or appointment flow.
- Ex. 3–4 cover the two PAIN sub-cases we expect: explicit numeric
  intensity, and intensity inferred from adjectives (which should
  set `clarificationNeeded = true` because a 7 inferred from "bad"
  is a guess).
- Ex. 5 shows the STIFFNESS pattern: a location + a movement-ability
  phrase. The model should not invent an intensity number here.
- Ex. 6–7 cover ACTIVITY — the happy path (all three numbers) and the
  "no distance" variant that needs clarification.
- Ex. 8–9 cover SLEEP — full information, and quality-only (the
  model has to infer duration from "terrible" which is weak
  evidence; clarify).
- Ex. 10 is the critical "don't cross the streams" case — a
  non-health request must come back `UNKNOWN`, never a spurious
  tracker.

## Tuning knobs

- `temperature = 0.1` — deterministic schema adherence. Parsing is
  extraction, not creative writing.
- `max_tokens = 500` — the tracker payloads are smaller than
  appointment (no dates, fewer strings), so the existing 500-token
  cap is already comfortable headroom.
