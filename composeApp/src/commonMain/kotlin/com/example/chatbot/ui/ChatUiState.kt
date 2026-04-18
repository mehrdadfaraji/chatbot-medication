package com.example.chatbot.ui

/**
 * Transient UI state for a single in-flight turn of the chat.
 *
 * The list of confirmed messages lives on [ChatViewModel.messages];
 * [ChatUiState] only describes what's happening *right now* for the
 * turn the user just kicked off.
 *
 * Lifecycle: [Idle] → [Loading] → [Streaming] → [Idle] on success,
 * or any state → [Error] on failure.
 */
sealed class ChatUiState {

    /** Nothing in flight — input is enabled, no indicator shown. */
    data object Idle : ChatUiState()

    /** Request sent, awaiting the first token. UI shows a typing indicator. */
    data object Loading : ChatUiState()

    /**
     * Tokens are arriving. [partial] is the cumulative assistant reply so
     * far; the UI can render it as a live bubble before it's committed to
     * the message list.
     */
    data class Streaming(val partial: String) : ChatUiState()

    /** Streaming failed. [cause] is kept for logging; [message] is UI-ready. */
    data class Error(val message: String, val cause: Throwable? = null) : ChatUiState()
}
