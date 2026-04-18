package com.example.chatbot.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * The envelope emitted on every `data:` line of Claude's SSE stream.
 *
 * A single Claude turn produces a sequence of events:
 *
 *   message_start
 *   ├── content_block_start   (type = "text")
 *   ├── content_block_delta   (delta.type = "text_delta", delta.text = "Hel")
 *   ├── content_block_delta   (delta.type = "text_delta", delta.text = "lo")
 *   ├── …
 *   ├── content_block_stop
 *   ├── message_delta         (usage, stop_reason)
 *   └── message_stop
 *
 * We only care about `content_block_delta` for emitting tokens and
 * `message_stop` as the terminator. Every other event is ignored.
 * [index] is kept because future multi-content-block responses
 * (e.g. tool_use blocks alongside text) will need to route tokens
 * per block.
 *
 * Decoded with a JSON config that has `ignoreUnknownKeys = true`
 * so unmapped fields on other event types don't fail parsing.
 */
@Serializable
internal data class StreamDelta(
    val type: String,
    val index: Int? = null,
    val delta: ContentDelta? = null,
)

/**
 * The inner `delta` object on a `content_block_delta` event.
 *
 *   {"type":"text_delta","text":"Hello"}
 *
 * Claude also emits `input_json_delta` for tool use — we don't map
 * those fields, so they're silently dropped by `ignoreUnknownKeys`.
 */
@Serializable
internal data class ContentDelta(
    val type: String,
    val text: String? = null,
)
