package com.example.chatbot.domain

/**
 * Lifecycle of an on-device LLM.
 *
 * Unlike the remote backends, a local model has a noticeable warm-up
 * step (Gemma 2B takes ~2–5 s to memory-map and JIT on first use). We
 * surface that state separately from [com.example.chatbot.ui.ChatUiState]
 * so the UI can render a distinct "Loading Gemma…" affordance instead
 * of a generic typing indicator.
 *
 * Terminal states are [Ready] and [Failed]; [NotLoaded] and [Loading]
 * are transient.
 */
sealed interface ModelLoadState {
    /** Repository has been constructed but [sendMessage] hasn't been called yet. */
    data object NotLoaded : ModelLoadState

    /** Weights are being mmap'd / the native interpreter is warming up. */
    data object Loading : ModelLoadState

    /** Ready to generate; subsequent turns have no additional load cost. */
    data object Ready : ModelLoadState

    /** Load failed — usually an OOM or a missing / mis-packaged model asset. */
    data class Failed(val message: String, val cause: Throwable? = null) : ModelLoadState
}
