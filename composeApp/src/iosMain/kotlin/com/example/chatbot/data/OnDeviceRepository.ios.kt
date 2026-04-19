package com.example.chatbot.data

import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import com.example.chatbot.domain.Role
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

/**
 * iOS implementation of [OnDeviceRepository]. Delegates to a Swift-side
 * [GemmaBridge] (`GemmaLlmBridgeImpl` in `iosApp/`) that wraps
 * MediaPipe's `MPPLLMInference`.
 *
 * We don't cinterop directly against MediaPipe's Obj-C API from
 * `iosMain` for two reasons:
 *   1. iosApp depends on the KMP framework, not the reverse — so the
 *      framework can't see iosApp's CocoaPods-installed headers.
 *   2. Going through a hand-written Swift shim keeps all of the
 *      streaming glue (progress blocks, NSError handling, modelPath
 *      resolution against `Bundle.main`) on the Swift side, where it's
 *      easy to read and test.
 *
 * All the streaming, cancellation and cumulative/incremental dedupe
 * logic mirrors the Android implementation so the two platforms behave
 * identically from the ViewModel's point of view.
 */
actual class OnDeviceRepository internal constructor(
    private val bridge: GemmaBridge,
) : AiRepository {

    private val _loadState = MutableStateFlow<ModelLoadState>(
        if (bridge.isReady) ModelLoadState.Ready else ModelLoadState.Loading,
    )
    actual val loadState: StateFlow<ModelLoadState> = _loadState.asStateFlow()

    private val lock = Mutex()

    // See OnDeviceRepository.android.kt for the full rationale on
    // cumulative vs incremental output — MediaPipe on iOS exhibits the
    // same ambiguity and the same "compare against previous full text,
    // slice the tail" trick handles both modes safely.
    //
    // Plain `var` is safe here because (a) Kotlin/Native's new memory
    // model (default since 1.7.20) allows shared mutable state across
    // threads and (b) access is serialised by [lock] around each
    // sendMessage invocation. The GemmaBridge callbacks only fire
    // during a generate() call, which we're actively suspended on
    // inside the locked region.
    private var lastEmittedText: String = ""

    // Holds the currently active sendMessage() turn's sink so the
    // GemmaBridge callbacks (which fire on an arbitrary background
    // queue) can route tokens into the right flow.
    private var activeTurn: TurnState? = null

    init {
        // Subscribe synchronously; Swift fires the matching callback
        // immediately if warm-up is already done.
        bridge.addReadyListener(
            onReady = { _loadState.value = ModelLoadState.Ready },
            onError = { message ->
                _loadState.value = ModelLoadState.Failed(message = message)
            },
        )
    }

    actual override fun sendMessage(history: List<Message>): Flow<String> = flow {
        lock.withLock {
            if (!bridge.isReady) {
                // Mirror the native exception path; the ViewModel has
                // try/catch that surfaces this into the assistant bubble.
                error(
                    "On-device model is still loading. Try again in a moment.",
                )
            }

            val channel = Channel<String>(capacity = Channel.UNLIMITED)
            val completion = CompletableDeferred<Unit>()
            val turn = TurnState(channel, completion)
            activeTurn = turn
            lastEmittedText = ""

            try {
                bridge.generate(
                    prompt = buildPrompt(history),
                    onToken = { raw ->
                        val t = activeTurn ?: return@generate
                        val prev = lastEmittedText
                        val delta = when {
                            // Cumulative: strip the prefix we already saw.
                            prev.isNotEmpty() &&
                                raw.length > prev.length &&
                                raw.startsWith(prev) ->
                                raw.substring(prev.length)
                            // Incremental: treat as-is.
                            else -> raw
                        }
                        lastEmittedText = raw
                        if (delta.isNotEmpty()) t.channel.trySend(delta)
                    },
                    onDone = {
                        val t = activeTurn ?: return@generate
                        t.channel.close()
                        t.completion.complete(Unit)
                    },
                    onError = { message ->
                        val t = activeTurn ?: return@generate
                        t.channel.close(RuntimeException(message))
                        t.completion.complete(Unit)
                    },
                )

                for (delta in channel) emit(delta)
            } finally {
                // If the collector was cancelled mid-stream, wait for
                // Swift to finish its native call before releasing the
                // mutex — MediaPipe has no iOS cancel API in 0.10.21,
                // so the safest thing is to let the current generation
                // drain before the next one starts.
                kotlinx.coroutines.withContext(NonCancellable) {
                    runCatching { completion.await() }
                }
                activeTurn = null
                lastEmittedText = ""
                while (channel.tryReceive().getOrNull() != null) Unit
                channel.close()
            }
        }
    }.flowOn(Dispatchers.Default)

    actual fun close() {
        bridge.cancel()
        activeTurn?.channel?.close()
        activeTurn = null
        lastEmittedText = ""
    }

    private fun buildPrompt(history: List<Message>): String {
        // Same Gemma chat template as the Android implementation.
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

    private data class TurnState(
        val channel: Channel<String>,
        val completion: CompletableDeferred<Unit>,
    )
}

/**
 * Creates the iOS [OnDeviceRepository] from the Swift-registered bridge.
 *
 * Callers should gate this behind `isOnDeviceAvailable()` — which in
 * turn checks [GemmaBridgeHolder] — so that if the Swift side hasn't
 * wired up the bridge yet (e.g. on a fresh dev checkout) the app
 * gracefully falls back to the remote/Fake repository instead of
 * throwing at construction time.
 */
actual fun createOnDeviceRepository(): OnDeviceRepository {
    val bridge = GemmaBridgeHolder.bridge
        ?: error(
            "GemmaBridge has not been registered. Set " +
                "GemmaBridgeHolder.bridge from iOSApp.init() before " +
                "creating any ChatViewModel, or gate this call behind " +
                "isOnDeviceAvailable().",
        )
    return OnDeviceRepository(bridge)
}
