package com.example.chatbot.data.ondevice

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import com.example.chatbot.di.ApplicationContextHolder

private const val TAG          = "NerClient"
private const val MODEL_ASSET  = "medical_ner_model.onnx"
private const val VOCAB_ASSET  = "vocab.txt"
private const val MAX_LENGTH   = 128

/**
 * Android implementation of [NerClient] backed by ONNX Runtime for Android
 * (`com.microsoft.onnxruntime:onnxruntime-android`).
 *
 * ### Asset wiring
 *
 * The model and vocabulary are read from Android assets at run-time.
 * Both files are bundled via the existing Gradle directive:
 *   ```kotlin
 *   sourceSets.getByName("main").assets.srcDirs(rootProject.file("model"))
 *   ```
 * So placing `medical_ner_model.onnx` and `vocab.txt` in the project's
 * `model/` directory is all that's needed — no other build changes.
 *
 * ### Lazy initialisation
 *
 * [vocab] is loaded eagerly in the constructor (it's small, ~500 KB).
 * The ONNX session is initialised lazily on the first [extractEntities]
 * call so construction remains cheap.
 *
 * ### Thread safety
 *
 * ONNX Runtime's Java API is thread-safe for concurrent run() calls
 * on the same session.  We still guard session creation with a check
 * against null to avoid redundant double-initialisation.
 */
actual class NerClient(private val context: Context) {

    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()

    @Volatile
    private var session: OrtSession? = null

    private val tokenizer: WordPieceTokenizer by lazy {
        val lines = try {
            context.assets.open(VOCAB_ASSET).bufferedReader().readLines()
        } catch (e: Exception) {
            Log.w(TAG, "vocab.txt not found in assets — NER will return empty results", e)
            emptyList()
        }
        WordPieceTokenizer(lines)
    }

    private fun ensureSession(): OrtSession? {
        session?.let { return it }
        return try {
            val bytes = context.assets.open(MODEL_ASSET).readBytes()
            OrtSession(env, bytes, OrtSession.SessionOptions()).also { session = it }
        } catch (e: Exception) {
            Log.w(TAG, "$MODEL_ASSET not found in assets — NER disabled", e)
            null
        }
    }

    actual fun extractEntities(text: String): List<NerEntity> {
        val s = ensureSession() ?: return emptyList()

        return try {
            val out = tokenizer.tokenize(text, MAX_LENGTH)

            // Shape: [batch=1, seq_len]
            val inputIds   = Array(1) { out.inputIds }
            val attnMask   = Array(1) { out.attentionMask }
            val tokenTypes = Array(1) { out.tokenTypeIds }

            val inputs: Map<String, OnnxTensor> = buildMap {
                put("input_ids",      OnnxTensor.createTensor(env, inputIds))
                put("attention_mask", OnnxTensor.createTensor(env, attnMask))
                put("token_type_ids", OnnxTensor.createTensor(env, tokenTypes))
            }

            val result = s.run(inputs)
            result.use {
                // Output shape: [batch=1, seq_len, num_labels]
                @Suppress("UNCHECKED_CAST")
                val logits = (result[0].value as Array<Array<FloatArray>>)[0]
                decodeBioEntities(out, logits)
            }
        } catch (e: Exception) {
            Log.e(TAG, "NER inference failed", e)
            emptyList()
        }
    }

    actual fun close() {
        session?.close()
        session = null
    }
}

actual fun createNerClient(): NerClient = NerClient(ApplicationContextHolder.context)
