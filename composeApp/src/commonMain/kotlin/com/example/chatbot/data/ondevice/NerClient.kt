package com.example.chatbot.data.ondevice

/**
 * A labelled span extracted from free text by the on-device NER model.
 *
 * @property text  The surface form (whitespace-joined words for the span).
 * @property label One of the 15 entity types the model was trained on:
 *   DRUG, DOSAGE, FREQUENCY, DURATION, BODY_PART, PAIN_TYPE, INTENSITY,
 *   ACTIVITY_TYPE, DISTANCE, DURATION_TIME, SLEEP_DURATION, SLEEP_QUALITY,
 *   APPT_TYPE, APPT_LOCATION, REMINDER_TIME.
 */
data class NerEntity(
    val text:  String,
    val label: String,
)

/**
 * On-device NER client backed by a fine-tuned NeuroBERT-Mini ONNX model.
 *
 * This is an `expect` class because ONNX Runtime ships separate SDKs per
 * platform:
 *   - Android: `com.microsoft.onnxruntime:onnxruntime-android` (JVM API).
 *   - iOS:     `onnxruntime-objc` CocoaPod (Obj-C API), bridged from
 *              Kotlin/Native via a Swift wrapper (not yet wired up —
 *              see [NerClient.ios.kt] for the stub and TODOs).
 *
 * ### Asset files
 *
 * Both platforms need two files bundled with the app:
 *   - `medical_ner_model.onnx`  (~10 MB, quantized INT8 NeuroBERT-Mini)
 *   - `vocab.txt`               (~500 KB, standard BERT vocabulary)
 *
 * Drop them into `model/` at the project root — the existing Gradle
 * `assets.srcDirs(rootProject.file("model"))` directive picks them up
 * automatically for Android.  For iOS, add them to the Xcode project's
 * Copy Bundle Resources phase (or keep them in the Xcode group under
 * `iosApp/iosApp/Resources/`).
 *
 * ### Lifecycle
 *
 * Construction is lightweight.  The ONNX session is initialised lazily
 * on the first [extractEntities] call (or eagerly in [createNerClient]).
 * Call [close] from the ViewModel's `onCleared` to release the native
 * inference session and free off-heap memory.
 */
expect class NerClient {
    /**
     * Run the NER model on [text] and return the detected entities.
     *
     * Returns an empty list if the model files are not present or if the
     * platform's ONNX Runtime support is not yet wired up (iOS stub).
     *
     * This is a blocking call — run it on a background dispatcher.
     */
    fun extractEntities(text: String): List<NerEntity>

    /** Release the ONNX session and free native resources. */
    fun close()
}

/** Platform-specific factory, analogous to [createOnDeviceRepository]. */
expect fun createNerClient(): NerClient

// ── Shared label map ──────────────────────────────────────────────────────────

/**
 * The ordered list of BIO labels the model outputs, matching the
 * `label_list` used in `ml/train_ner_colab.py`.
 *
 * Index 0 is always "O" (outside); even indices are B- tags, odd (except 0)
 * are I- tags.  Shared by both actuals and by [OnDeviceHealthParser].
 */
val NER_LABELS: List<String> = listOf(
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
)

/**
 * Decode token-level logits from the ONNX model into a list of [NerEntity].
 *
 * Placed in commonMain so both platform actuals share the same BIO-decoding
 * logic — no risk of the platforms diverging.
 *
 * @param output    The tokenizer output that produced [logits].
 * @param logits    Shape `[seq_len][num_labels]` — the raw ONNX output for a
 *                  single example (the batch dimension is already stripped).
 */
fun decodeBioEntities(output: TokenizerOutput, logits: Array<FloatArray>): List<NerEntity> {
    // Use only the first sub-word token per word (standard for NER).
    val wordLabels = mutableMapOf<Int, Int>()
    for (i in logits.indices) {
        val wordIdx = output.wordIds[i] ?: continue
        if (wordIdx in wordLabels) continue            // first sub-word wins
        wordLabels[wordIdx] = logits[i].indices.maxByOrNull { logits[i][it] } ?: 0
    }

    val entities  = mutableListOf<NerEntity>()
    var curLabel  = ""
    val curWords  = mutableListOf<String>()

    fun flush() {
        if (curWords.isNotEmpty()) {
            entities.add(NerEntity(text = curWords.joinToString(" "), label = curLabel))
            curWords.clear()
            curLabel = ""
        }
    }

    for (wordIdx in output.words.indices) {
        val labelId = wordLabels[wordIdx] ?: 0
        val label   = NER_LABELS.getOrElse(labelId) { "O" }

        when {
            label.startsWith("B-") -> {
                flush()
                curLabel = label.removePrefix("B-")
                curWords.add(output.words[wordIdx])
            }
            label.startsWith("I-") &&
                curWords.isNotEmpty() &&
                label.removePrefix("I-") == curLabel -> {
                curWords.add(output.words[wordIdx])
            }
            else -> flush()
        }
    }
    flush()

    return entities
}
