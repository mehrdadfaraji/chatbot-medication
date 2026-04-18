package com.example.chatbot.data

import android.content.Context
import android.util.Log
import com.example.chatbot.BuildConfig
import com.example.chatbot.di.ApplicationContextHolder
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import com.example.chatbot.domain.Role
import com.google.mediapipe.tasks.core.ErrorListener
import com.google.mediapipe.tasks.core.OutputHandler.ProgressListener
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInference.LlmInferenceOptions
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Android implementation of [OnDeviceRepository] powered by MediaPipe's
 * `LlmInference` task. Wraps the native listener API into a Kotlin Flow
 * of text deltas, matching the shape the ViewModel already expects from
 * the remote repositories.
 *
 * ### MediaPipe 0.10.14 API quirks
 *
 *  - `generateResponseAsync(prompt)` takes only the prompt. The
 *    progress + error callbacks live on `LlmInferenceOptions`, set
 *    once at `createFromOptions` time and reused for every turn.
 *  - That means callbacks fire against *class-level* state — we stash
 *    the current flow's channel + a completion deferred in `@Volatile`
 *    fields and let the singleton listener route into them.
 *
 * ### Load strategy
 *
 *  1. Asset `.bin` is copied once from APK assets → `cacheDir` so the
 *     interpreter can `mmap` it directly (MediaPipe won't accept an
 *     `AssetFileDescriptor`, only a filesystem path).
 *  2. `LlmInference.createFromOptions` runs on [Dispatchers.Default]
 *     (IO is internal in commonMain, and for a single one-shot load
 *     either dispatcher is fine — we're waiting on disk + CPU warmup).
 *  3. [loadState] transitions NotLoaded → Loading → Ready so the UI
 *     can render a one-time "Loading Gemma…" banner.
 *
 * ### Concurrency
 *
 * MediaPipe's session is not re-entrant and the native thread running
 * `generateResponseAsync` keeps going until it emits `done = true` —
 * there is no cancel API in 0.10.14. A [Mutex] serialises turns, and
 * inside each turn we wait (under [NonCancellable]) for the native
 * side to finish before releasing the lock, so a rapid-fire "send"
 * from the ViewModel can't start a second generation on top of a
 * still-running one.
 */
actual class OnDeviceRepository internal constructor(
    private val appContext: Context,
    private val modelAssetName: String,
    private val maxTokens: Int = DEFAULT_MAX_TOKENS,
    private val temperature: Float = DEFAULT_TEMPERATURE,
    private val topK: Int = DEFAULT_TOP_K,
) : AiRepository {

    private val _loadState = MutableStateFlow<ModelLoadState>(ModelLoadState.NotLoaded)
    actual val loadState: StateFlow<ModelLoadState> = _loadState.asStateFlow()

    private val lock = Mutex()

    @Volatile
    private var inference: LlmInference? = null

    // Per-turn state threaded through the singleton listeners. `@Volatile`
    // reads are fine because only one sendMessage runs at a time (lock).
    @Volatile
    private var activeChannel: Channel<String>? = null

    @Volatile
    private var activeCompletion: CompletableDeferred<Unit>? = null

    // Some MediaPipe builds emit cumulative strings (each call is the full
    // generation so far), others emit deltas (each call is just the new
    // chunk). We handle both by remembering the previous *text* — not just
    // its length — and slicing the new tail off when the new value extends
    // the old one. Comparing against the previous text (instead of the
    // first `prev` chars of `value` itself) matters: the naive check
    // `value.startsWith(value.substring(0, prev))` is trivially true and
    // would silently swallow tokens in the incremental case.
    private val lastEmittedText = AtomicReference("")

    private val resultListener = ProgressListener<String> { value, done ->
        val ch = activeChannel
        val text = value ?: ""
        val prev = lastEmittedText.get()
        val delta = when {
            // Cumulative case: new value starts with the previous cumulative
            // string. Emit only the new tail.
            prev.isNotEmpty() && text.length > prev.length && text.startsWith(prev) ->
                text.substring(prev.length)
            // Incremental case: MediaPipe handed us just the new chunk.
            else -> text
        }
        // Track cumulative growth; incremental chunks overwrite and the
        // next call's `text.startsWith(prev)` check will fail, keeping us
        // correctly in the incremental branch.
        lastEmittedText.set(text)

        if (delta.isNotEmpty()) ch?.trySend(delta)
        if (done) {
            ch?.close()
            activeCompletion?.complete(Unit)
        }
    }

    private val errorListener = ErrorListener { ex ->
        Log.e(TAG, "MediaPipe reported a generation error", ex)
        activeChannel?.close(ex)
        // Unblock the awaiting sendMessage so it can propagate up.
        activeCompletion?.complete(Unit)
    }

    actual override fun sendMessage(history: List<Message>): Flow<String> = flow {
        val engine = ensureLoaded()

        lock.withLock {
            val channel = Channel<String>(capacity = Channel.UNLIMITED)
            val completion = CompletableDeferred<Unit>()
            activeChannel = channel
            activeCompletion = completion
            lastEmittedText.set("")

            try {
                engine.generateResponseAsync(buildPrompt(history))
                for (delta in channel) {
                    emit(delta)
                }
            } finally {
                // If the collector was cancelled mid-stream, the channel's
                // `for` loop exits early. Wait (uncancellably) for the
                // native side to actually finish before releasing the
                // mutex — otherwise the next turn would call
                // generateResponseAsync on an engine that's still busy.
                withContext(NonCancellable) {
                    runCatching { completion.await() }
                }
                activeChannel = null
                activeCompletion = null
                lastEmittedText.set("")
                // Drain any stragglers the listener wrote after close()
                // was observed; prevents leaks on ultra-fast cancel.
                while (channel.tryReceive().getOrNull() != null) Unit
                channel.close()
            }
        }
    }.flowOn(Dispatchers.Default)

    private suspend fun ensureLoaded(): LlmInference {
        inference?.let { return it }
        _loadState.value = ModelLoadState.Loading
        return try {
            withContext(Dispatchers.Default) {
                val modelPath = copyModelToCacheIfNeeded()
                val options = LlmInferenceOptions.builder()
                    .setModelPath(modelPath)
                    .setMaxTokens(maxTokens)
                    .setTopK(topK)
                    .setTemperature(temperature)
                    .setResultListener(resultListener)
                    .setErrorListener(errorListener)
                    .build()
                val engine = LlmInference.createFromOptions(appContext, options)
                inference = engine
                _loadState.value = ModelLoadState.Ready
                engine
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialise on-device Gemma", t)
            _loadState.value = ModelLoadState.Failed(
                message = t.message ?: "Unknown model load failure",
                cause = t,
            )
            throw t
        }
    }

    /**
     * AAPT stores assets inside the APK's zip; `LlmInference` needs a
     * real filesystem path it can `mmap`. On first launch we stream the
     * asset into `cacheDir` (~1.3 GB, takes a few seconds on a real
     * device, longer on slow emulator storage). Subsequent launches
     * reuse the cached file.
     */
    private fun copyModelToCacheIfNeeded(): String {
        val dst = File(appContext.cacheDir, modelAssetName)
        val expectedSize = runCatching {
            appContext.assets.openFd(modelAssetName).use { it.length }
        }.getOrNull()

        if (dst.exists() && (expectedSize == null || dst.length() == expectedSize)) {
            return dst.absolutePath
        }

        Log.i(TAG, "Copying $modelAssetName to ${dst.absolutePath} (first launch)")
        appContext.assets.open(modelAssetName).use { input ->
            dst.outputStream().use { output -> input.copyTo(output) }
        }
        return dst.absolutePath
    }

    private fun buildPrompt(history: List<Message>): String {
        // Gemma 2B instruction-tuned expects a specific chat template.
        // Template: <start_of_turn>user\nHi<end_of_turn>\n<start_of_turn>model\n…
        // Gemma has no distinct "system" role — we fold any system
        // messages into the leading user turn.
        return buildString {
            for (m in history) {
                val role = when (m.role) {
                    Role.User, Role.System -> "user"
                    Role.Assistant -> "model"
                }
                append("<start_of_turn>")
                append(role)
                append('\n')
                append(m.content)
                append("<end_of_turn>\n")
            }
            append("<start_of_turn>model\n")
        }
    }

    actual fun close() {
        runCatching { inference?.close() }
        inference = null
        _loadState.value = ModelLoadState.NotLoaded
    }

    companion object {
        private const val TAG = "OnDeviceRepository"
        // maxTokens = total decoded length per turn. 512 is plenty for
        // chat turns; bump for long-form generation.
        private const val DEFAULT_MAX_TOKENS = 512
        private const val DEFAULT_TEMPERATURE = 0.8f
        private const val DEFAULT_TOP_K = 40
    }
}

actual fun createOnDeviceRepository(): OnDeviceRepository {
    return OnDeviceRepository(
        appContext = ApplicationContextHolder.context,
        modelAssetName = BuildConfig.GEMMA_MODEL_ASSET_NAME,
    )
}
