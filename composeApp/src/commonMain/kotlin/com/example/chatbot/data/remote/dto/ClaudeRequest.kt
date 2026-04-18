package com.example.chatbot.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * POST /v1/messages request body.
 *
 * Docs: https://docs.anthropic.com/en/api/messages
 *
 * Only the fields we actually use are modeled. [stream] is a `val`
 * with a default of `true` because the repository is built around
 * SSE — callers can pass `stream = false` for a non-streaming
 * fallback but the repository doesn't currently do that.
 */
@Serializable
internal data class ClaudeRequest(
    val model: String,
    @SerialName("max_tokens") val maxTokens: Int,
    val messages: List<ClaudeMessage>,
    val system: String? = null,
    val stream: Boolean = true,
    val temperature: Double? = null,
)

/**
 * One turn in the Claude conversation.
 *
 * [role] is the Claude-side string and must be exactly `"user"` or
 * `"assistant"` — Claude has no `system` role inside the message
 * list; system prompts go in [ClaudeRequest.system] instead.
 */
@Serializable
internal data class ClaudeMessage(
    val role: String,
    val content: String,
)
