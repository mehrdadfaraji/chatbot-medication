package com.example.chatbot.data

import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

/**
 * iOS placeholder. The real implementation bridges into MediaPipe's
 * `MPPLLMInference` via a Swift shim exposed through Obj-C interop —
 * that comes online once the `iosApp/Podfile` is set up and the
 * `cocoapods` Gradle plugin is enabled (Lesson 5, Part B).
 *
 * For now the class exists so `commonMain` compiles and the whole
 * expect/actual wire is provable end-to-end. Calling [sendMessage]
 * throws; the iOS build should continue to use [GroqRepository] (the
 * cloud fallback) via `provideAiRepository()`.
 */
actual class OnDeviceRepository internal constructor() : AiRepository {

    private val _loadState = MutableStateFlow<ModelLoadState>(
        ModelLoadState.Failed(
            message = "On-device inference on iOS is not wired yet. " +
                "Complete the Podfile + Swift bridge step to enable it.",
        ),
    )
    actual val loadState: StateFlow<ModelLoadState> = _loadState.asStateFlow()

    actual override fun sendMessage(history: List<Message>): Flow<String> = flow {
        throw UnsupportedOperationException(
            "OnDeviceRepository is not implemented on iOS yet. Use " +
                "provideAiRepository() to keep the remote (Groq) path " +
                "for now, then ship the MediaPipeTasksGenAI pod + Swift " +
                "wrapper to enable this class.",
        )
    }

    actual fun close() {
        // No-op until the Swift bridge exists.
    }
}

actual fun createOnDeviceRepository(): OnDeviceRepository = OnDeviceRepository()
