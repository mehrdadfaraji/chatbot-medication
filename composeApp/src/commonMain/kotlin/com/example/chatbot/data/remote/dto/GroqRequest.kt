package com.example.chatbot.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Request body for `POST https://api.groq.com/openai/v1/chat/completions`.
 *
 * Groq Cloud speaks the OpenAI chat-completions dialect. Notable differences
 * from Anthropic: the system prompt goes inside the `messages` array with
 * `role = "system"` (there is no top-level `system` field), and the stream
 * terminator is `data: [DONE]` rather than a typed `message_stop` event.
 */
@Serializable
internal data class GroqRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val stream: Boolean = true,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    val temperature: Double? = null,
)

@Serializable
internal data class GroqMessage(
    /** One of: `system`, `user`, `assistant`. */
    val role: String,
    val content: String,
)
