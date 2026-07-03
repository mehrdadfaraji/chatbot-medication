#!/usr/bin/env python3
"""
generate_training_data.py
─────────────────────────
Generates synthetic NER training examples for the medical-domain chatbot
using the Groq API.  Run this locally before the Colab fine-tuning step.

Requirements:
    pip install groq

Usage:
    export GROQ_API_KEY=gsk_...
    python ml/generate_training_data.py

Output:
    ml/medical_ner_dataset.json   ← 1 000 labelled examples
"""

import json
import os
import time
from groq import Groq

client = Groq(api_key=os.environ["GROQ_API_KEY"])

# ── prompt ────────────────────────────────────────────────────────────────────

SYSTEM = "You are a data-generation assistant. Return only valid JSON — no prose, no markdown fences."

USER_TEMPLATE = """Generate {n} labeled NER training examples for a health-tracking app.
Each example is a sentence a user might type.

Return ONLY a JSON array in this exact format:
[
  {{
    "text": "Amoxicillin 500mg three times a day for 7 days",
    "entities": [
      {{"start": 0,  "end": 11, "label": "DRUG"}},
      {{"start": 12, "end": 17, "label": "DOSAGE"}},
      {{"start": 18, "end": 35, "label": "FREQUENCY"}},
      {{"start": 40, "end": 46, "label": "DURATION"}}
    ]
  }}
]

Entity labels:
  DRUG          medication name              "Amoxicillin", "Ibuprofen", "Metformin"
  DOSAGE        amount + unit                "500mg", "10ml", "1000 IU"
  FREQUENCY     how often                    "twice daily", "3x a day", "every 8 hours"
  DURATION      how long                     "for 7 days", "for 2 weeks", "ongoing"
  BODY_PART     location                     "lower back", "knees", "neck"
  PAIN_TYPE     sensation                    "sharp", "dull", "burning"
  INTENSITY     pain level                   "7 out of 10", "severe", "mild"
  ACTIVITY_TYPE exercise type                "run", "walk", "jog"
  DISTANCE      how far                      "5km", "3 miles"
  DURATION_TIME exercise duration            "28 minutes", "1 hour"
  SLEEP_DURATION hours slept                 "7 hours", "less than 4 hours"
  SLEEP_QUALITY  sleep quality               "poor", "good", "perfect"
  APPT_TYPE     appointment category         "dentist", "doctor", "blood test"
  APPT_LOCATION where                        "Smile Clinic", "City Hospital"
  REMINDER_TIME when to remind               "30 minutes before", "1 hour ahead"

Rules:
- `start` and `end` are character offsets into `text` (end is exclusive).
- Every character offset must be exact — verify by slicing text[start:end].
- Cover all 15 label types across the batch; vary sentence length and phrasing.
- Include realistic typos and informal phrasing.
- Do NOT include any explanation or markdown.  Return ONLY the JSON array."""


# ── generation loop ───────────────────────────────────────────────────────────

def fetch_batch(n: int = 20, retries: int = 3) -> list[dict]:
    for attempt in range(retries):
        try:
            resp = client.chat.completions.create(
                model="llama-3.3-70b-versatile",
                messages=[
                    {"role": "system", "content": SYSTEM},
                    {"role": "user",   "content": USER_TEMPLATE.format(n=n)},
                ],
                temperature=0.9,
                max_tokens=3000,
            )
            raw = resp.choices[0].message.content.strip()
            # Strip any accidental fencing
            raw = raw.removeprefix("```json").removeprefix("```").removesuffix("```").strip()
            return json.loads(raw)
        except Exception as e:
            print(f"  attempt {attempt + 1} failed: {e}")
            if attempt < retries - 1:
                time.sleep(2 ** attempt)
    return []


def validate(examples: list[dict]) -> list[dict]:
    """Drop examples whose entity offsets don't match the text."""
    clean = []
    for ex in examples:
        text = ex.get("text", "")
        valid = True
        for ent in ex.get("entities", []):
            s, e = ent.get("start", -1), ent.get("end", -1)
            if s < 0 or e <= s or e > len(text):
                valid = False
                break
        if valid:
            clean.append(ex)
    return clean


def main():
    target     = 1000
    batch_size = 20
    all_examples: list[dict] = []

    batches_needed = -(-target // batch_size)   # ceiling division
    print(f"Generating {target} examples in {batches_needed} batches of {batch_size}…")

    for i in range(batches_needed):
        remaining = target - len(all_examples)
        n = min(batch_size, remaining)
        batch = fetch_batch(n)
        batch = validate(batch)
        all_examples.extend(batch)
        print(f"  batch {i + 1:02d}/{batches_needed}: got {len(batch)} valid → total {len(all_examples)}")
        if len(all_examples) >= target:
            break
        time.sleep(0.5)   # stay inside free-tier rate limits

    out_path = "ml/medical_ner_dataset.json"
    os.makedirs("ml", exist_ok=True)
    with open(out_path, "w") as f:
        json.dump(all_examples[:target], f, indent=2, ensure_ascii=False)

    print(f"\nDone.  {len(all_examples[:target])} examples saved to {out_path}")


if __name__ == "__main__":
    main()
