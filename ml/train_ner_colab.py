"""
train_ner_colab.py
──────────────────
Fine-tunes NeuroBERT-Mini on the generated medical NER dataset, then
exports to ONNX and quantizes to INT8.

Run this inside a Google Colab notebook (free T4 GPU):
  1.  Upload ml/medical_ner_dataset.json to Colab or mount Drive.
  2.  Run the cells in order (each cell block below is separated by # ── CELL).
  3.  Download ml/medical_ner_onnx_quantized/ when done.

Expected output size: ~8–12 MB for the quantized .onnx + ~500 KB vocab.txt.
Training time: ~20 min on a free T4.
"""

# ── CELL 1 ── install ─────────────────────────────────────────────────────────
# !pip install -q transformers datasets seqeval optimum[onnxruntime] onnx

# ── CELL 2 ── label schema ───────────────────────────────────────────────────

LABEL_LIST = [
    "O",
    "B-DRUG",          "I-DRUG",
    "B-DOSAGE",        "I-DOSAGE",
    "B-FREQUENCY",     "I-FREQUENCY",
    "B-DURATION",      "I-DURATION",
    "B-BODY_PART",     "I-BODY_PART",
    "B-PAIN_TYPE",     "I-PAIN_TYPE",
    "B-INTENSITY",     "I-INTENSITY",
    "B-ACTIVITY_TYPE", "I-ACTIVITY_TYPE",
    "B-DISTANCE",      "I-DISTANCE",
    "B-DURATION_TIME", "I-DURATION_TIME",
    "B-SLEEP_DURATION","I-SLEEP_DURATION",
    "B-SLEEP_QUALITY", "I-SLEEP_QUALITY",
    "B-APPT_TYPE",     "I-APPT_TYPE",
    "B-APPT_LOCATION", "I-APPT_LOCATION",
    "B-REMINDER_TIME", "I-REMINDER_TIME",
]

LABEL2ID = {l: i for i, l in enumerate(LABEL_LIST)}
ID2LABEL = {i: l for i, l in enumerate(LABEL_LIST)}

# ── CELL 3 ── load + convert dataset ─────────────────────────────────────────

import json
from datasets import Dataset

# Upload medical_ner_dataset.json to Colab first, or adjust path.
with open("medical_ner_dataset.json") as f:
    raw_data = json.load(f)


def char_spans_to_bio(text: str, entities: list[dict]) -> tuple[list[str], list[str]]:
    """Convert character-level entity spans to BIO word-token tags.

    Strategy: split on whitespace, compute each word's character range,
    then for each entity span mark the first overlapping word as B- and
    subsequent overlapping words as I-.
    """
    words = text.split()
    tags  = ["O"] * len(words)

    # Build (start_char, end_char) for each word token
    offsets: list[tuple[int, int]] = []
    cursor = 0
    for w in words:
        start = text.index(w, cursor)
        offsets.append((start, start + len(w)))
        cursor = start + len(w)

    # Sort entities by start offset so B comes before I when spans overlap
    for ent in sorted(entities, key=lambda e: e["start"]):
        e_start, e_end, label = ent["start"], ent["end"], ent["label"]
        first = True
        for wi, (ws, we) in enumerate(offsets):
            overlaps = ws < e_end and we > e_start
            if overlaps:
                tags[wi] = f"{'B' if first else 'I'}-{label}"
                first = False

    return words, tags


converted = []
for ex in raw_data:
    words, tags = char_spans_to_bio(ex["text"], ex["entities"])
    converted.append({
        "tokens":   words,
        "ner_tags": [LABEL2ID.get(t, 0) for t in tags],
    })

dataset = Dataset.from_list(converted).train_test_split(test_size=0.15, seed=42)
print(dataset)

# ── CELL 4 ── tokenise ────────────────────────────────────────────────────────

from transformers import AutoTokenizer

MODEL_NAME = "boltuix/NeuroBERT-Mini"
tokenizer  = AutoTokenizer.from_pretrained(MODEL_NAME)

MAX_LEN = 128


def tokenize_and_align(batch):
    tokenized = tokenizer(
        batch["tokens"],
        truncation=True,
        is_split_into_words=True,
        padding="max_length",
        max_length=MAX_LEN,
    )
    all_labels = []
    for i, raw_labels in enumerate(batch["ner_tags"]):
        word_ids  = tokenized.word_ids(batch_index=i)
        label_ids = []
        prev_word = None
        for wid in word_ids:
            if wid is None:
                label_ids.append(-100)          # special token → ignore
            elif wid != prev_word:
                label_ids.append(raw_labels[wid])   # first sub-word
            else:
                label_ids.append(-100)          # continuation sub-word → ignore
            prev_word = wid
        all_labels.append(label_ids)
    tokenized["labels"] = all_labels
    return tokenized


tokenised_ds = dataset.map(tokenize_and_align, batched=True)
print("Tokenisation done.")

# ── CELL 5 ── fine-tune ───────────────────────────────────────────────────────

from transformers import (
    AutoModelForTokenClassification,
    DataCollatorForTokenClassification,
    Trainer,
    TrainingArguments,
)
import numpy as np
from seqeval.metrics import classification_report, f1_score


model = AutoModelForTokenClassification.from_pretrained(
    MODEL_NAME,
    num_labels=len(LABEL_LIST),
    id2label=ID2LABEL,
    label2id=LABEL2ID,
    ignore_mismatched_sizes=True,
)


def compute_metrics(eval_pred):
    logits, labels = eval_pred
    preds = np.argmax(logits, axis=-1)

    true_preds, true_labels = [], []
    for pred_seq, label_seq in zip(preds, labels):
        p_row, l_row = [], []
        for p, l in zip(pred_seq, label_seq):
            if l != -100:
                p_row.append(ID2LABEL[p])
                l_row.append(ID2LABEL[l])
        true_preds.append(p_row)
        true_labels.append(l_row)

    return {"f1": f1_score(true_labels, true_preds)}


training_args = TrainingArguments(
    output_dir                  = "./medical_ner_model",
    eval_strategy               = "epoch",
    save_strategy               = "epoch",
    learning_rate               = 2e-5,
    per_device_train_batch_size = 32,
    per_device_eval_batch_size  = 32,
    num_train_epochs            = 5,
    weight_decay                = 0.01,
    load_best_model_at_end      = True,
    metric_for_best_model       = "f1",
    report_to                   = "none",
)

trainer = Trainer(
    model           = model,
    args            = training_args,
    train_dataset   = tokenised_ds["train"],
    eval_dataset    = tokenised_ds["test"],
    tokenizer       = tokenizer,
    data_collator   = DataCollatorForTokenClassification(tokenizer),
    compute_metrics = compute_metrics,
)

trainer.train()
print("\nFinal evaluation:")
print(classification_report(
    *zip(*[
        (ID2LABEL[l], ID2LABEL[p])
        for batch in trainer.get_eval_dataloader()
        for p_seq, l_seq in zip(
            np.argmax(trainer.predict(batch).predictions, axis=-1),
            batch["labels"].numpy()
        )
        for p, l in zip(p_seq, l_seq) if l != -100
    ])
))

# ── CELL 6 ── export to ONNX ─────────────────────────────────────────────────

from optimum.onnxruntime import ORTModelForTokenClassification

ort_model = ORTModelForTokenClassification.from_pretrained(
    "./medical_ner_model",
    export=True,
)
ort_model.save_pretrained("./medical_ner_onnx")
tokenizer.save_pretrained("./medical_ner_onnx")
print("ONNX model saved to ./medical_ner_onnx")

# ── CELL 7 ── INT8 quantisation ───────────────────────────────────────────────

from optimum.onnxruntime           import ORTQuantizer
from optimum.onnxruntime.configuration import AutoQuantizationConfig

quantizer = ORTQuantizer.from_pretrained("./medical_ner_onnx")
qconfig   = AutoQuantizationConfig.arm64(is_static=False, per_channel=False)

quantizer.quantize(
    save_dir            = "./medical_ner_onnx_quantized",
    quantization_config = qconfig,
)
tokenizer.save_pretrained("./medical_ner_onnx_quantized")

# ── CELL 8 ── size report ─────────────────────────────────────────────────────

import os

print("\nFinal artefacts:")
for fn in sorted(os.listdir("./medical_ner_onnx_quantized")):
    size_kb = os.path.getsize(f"./medical_ner_onnx_quantized/{fn}") / 1024
    print(f"  {fn:40s} {size_kb:8.1f} KB")

# ── CELL 9 ── smoke test ──────────────────────────────────────────────────────

from optimum.onnxruntime import ORTModelForTokenClassification as ORT
from transformers import pipeline, AutoTokenizer as AT

tok   = AT.from_pretrained("./medical_ner_onnx_quantized")
mdl   = ORT.from_pretrained("./medical_ner_onnx_quantized")
pipe  = pipeline("token-classification", model=mdl, tokenizer=tok, aggregation_strategy="simple")

tests = [
    "Amoxicillin 500mg three times a day for 7 days",
    "I have a dentist appointment at Smile Clinic next Monday at 9am",
    "ran 5km in 28 minutes this morning",
    "sharp lower back pain 7 out of 10",
    "slept 6 hours, quality was poor",
]

for t in tests:
    print(f"\n{t!r}")
    for ent in pipe(t):
        print(f"  [{ent['entity_group']:15s}] {ent['word']!r}")

# ── CELL 10 ── download ───────────────────────────────────────────────────────
# from google.colab import files
# import shutil, os
# shutil.make_archive("medical_ner_onnx_quantized", "zip", ".", "medical_ner_onnx_quantized")
# files.download("medical_ner_onnx_quantized.zip")

# After downloading, put the two files into your project:
#   model/medical_ner_model.onnx      ← model_quantized.onnx, renamed
#   model/vocab.txt                   ← vocab.txt
# They will be picked up automatically by the existing Gradle asset pipeline.
"""
"""
