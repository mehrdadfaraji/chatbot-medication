package com.example.chatbot.domain

import kotlinx.coroutines.flow.Flow

/**
 * Contract for sending a conversation to an AI backend and streaming the
 * assistant's reply back as chunks of text.
 *
 * Implementations live in `data/` and may be online (e.g. Ktor-based LLM
 * client) or offline (e.g. on-device / canned responses). The domain layer
 * never depends on those concrete choices.
 */
interface AiRepository {

    /**
     * Send the conversation [history] — where the last element is the new
     * user message — and stream the assistant's response token-by-token.
     *
     * Each emission is a text delta, not a cumulative string; callers
     * concatenate them to form the full reply.
     */
    fun sendMessage(history: List<Message>): Flow<String>
}
