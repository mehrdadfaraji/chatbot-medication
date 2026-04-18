package com.example.chatbot.data

import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Runs inference locally using the on-device Gemma 2B INT4 model via
 * MediaPipe's `LlmInference` task.
 *
 * This is an `expect` class because MediaPipe ships a separate SDK per
 * platform:
 *  - Android: `com.google.mediapipe:tasks-genai` (Kotlin-native).
 *  - iOS:     `MediaPipeTasksGenAI` / `MediaPipeTasksGenAIC` pods
 *             (Objective-C), reached from Kotlin/Native via a Swift
 *             wrapper that lives in `iosApp/`.
 *
 * Construction is cheap — weights are *not* read in the constructor
 * because we don't want to do ~2 GB of mmap work on the main thread.
 * The model loads lazily on the first [sendMessage] call, and progress
 * is surfaced through [loadState] so the UI can show a spinner exactly
 * once per process.
 *
 * `close()` releases native resources (the interpreter holds a large
 * off-heap arena). Call it from the ViewModel's `onCleared`.
 */
expect class OnDeviceRepository : AiRepository {

    /**
     * Observable lifecycle of the underlying LLM.
     *
     * Starts as [ModelLoadState.NotLoaded], flips to [ModelLoadState.Loading]
     * on the first generate call, and ends at [ModelLoadState.Ready] or
     * [ModelLoadState.Failed]. The state never regresses within a single
     * instance.
     */
    val loadState: StateFlow<ModelLoadState>

    override fun sendMessage(history: List<Message>): Flow<String>

    /** Dispose of the native interpreter and free off-heap memory. */
    fun close()
}

/**
 * Platform-specific factory.
 *
 * Needed because Android's MediaPipe constructor demands a `Context`
 * that doesn't exist in commonMain, and iOS's path starts from a Swift
 * singleton — neither fits cleanly into an `expect` class constructor.
 *
 * Returns an instance in [ModelLoadState.NotLoaded]; callers can either
 * warm it up eagerly (e.g. in a `LaunchedEffect` at app start) or let
 * the first message trigger the load.
 */
expect fun createOnDeviceRepository(): OnDeviceRepository
