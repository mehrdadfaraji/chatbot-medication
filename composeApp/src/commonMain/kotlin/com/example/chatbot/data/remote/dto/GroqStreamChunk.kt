package com.example.chatbot.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Single SSE event payload from Groq's streaming chat-completions endpoint.
 *
 * Wire shape (one line per event, between `data: ` and `\n`):
 * ```
 * {"id":"…","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"content":"Hello"},"finish_reason":null}]}
 * ```
 *
 * The last meaningful line has `finish_reason: "stop"` (or `"length"`, etc.)
 * with an empty delta; after that Groq emits the literal `data: [DONE]`.
 */
@Serializable
internal data class GroqStreamChunk(
    val id: String? = null,
    val choices: List<GroqChoice> = emptyList(),
)

@Serializable
internal data class GroqChoice(
    val index: Int = 0,
    val delta: GroqDelta? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
internal data class GroqDelta(
    val role: String? = null,
    val content: String? = null,
)
