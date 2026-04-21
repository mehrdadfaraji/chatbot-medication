package com.example.chatbot.data

import com.example.chatbot.data.remote.ClaudeJson
import com.example.chatbot.data.remote.claudeHttpClient
import com.example.chatbot.data.remote.dto.ClaudeMessage
import com.example.chatbot.data.remote.dto.ClaudeRequest
import com.example.chatbot.data.remote.dto.StreamDelta
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.Role
import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.SerializationException

/**
 * Real [AiRepository] that calls Anthropic's Messages API and streams
 * assistant text back via Server-Sent Events.
 *
 * The [AiRepository.sendMessage] contract emits **text deltas** (not
 * cumulative strings), which maps 1:1 onto Claude's
 * `content_block_delta` events — each delta's `text` field becomes
 * one emission of the returned `Flow<String>`.
 *
 * ### Wire format
 *
 * Claude's SSE stream looks like:
 *
 * ```
 * event: content_block_delta
 * data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Hel"}}
 *
 * event: content_block_delta
 * data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"lo"}}
 *
 * event: message_stop
 * data: {"type":"message_stop"}
 * ```
 *
 * We read the response as a raw [ByteReadChannel] line-by-line, only
 * look at `data:` lines (the `event:` line is redundant because the
 * JSON payload carries its own `type` field), decode the payload into
 * [StreamDelta], and dispatch by `type`. Blank separator lines and
 * events we don't care about (`message_start`, `content_block_start`,
 * etc.) are silently skipped thanks to
 * `ClaudeJson.ignoreUnknownKeys = true`.
 *
 * ### Cancellation
 *
 * The [ChatViewModel][com.example.chatbot.ui.ChatViewModel] cancels
 * its `streamingJob` when the user starts a new turn. That propagates
 * through the `channelFlow { }` builder to the `readUTF8Line` suspension
 * point in the SSE loop, which throws [kotlin.coroutines.cancellation.CancellationException]
 * out of `execute { }`, which closes the underlying HTTP connection.
 * No extra wiring needed.
 *
 * ### Errors
 *
 * - Non-2xx response: throws [ClaudeApiException] with status + body.
 * - `event: error` on the stream: throws [ClaudeApiException] with
 *   the raw JSON payload (enough to debug an overload / rate-limit
 *   without modelling the entire Anthropic error taxonomy).
 * - JSON decode failure on an individual event: skipped (so a single
 *   unknown event type doesn't tear down the whole stream).
 *
 * ### Not wired by default
 *
 * [ChatViewModel][com.example.chatbot.ui.ChatViewModel] still defaults
 * to [FakeAiRepository] — this class is only used when a caller
 * explicitly constructs it with a real API key, e.g.:
 *
 * ```kotlin
 * ChatViewModel(ClaudeRepository.create(apiKey = BuildConfig.CLAUDE_KEY))
 * ```
 */
class ClaudeRepository(
    private val client: HttpClient,
    private val model: String = DEFAULT_MODEL,
    private val maxTokens: Int = DEFAULT_MAX_TOKENS,
    private val systemPrompt: String? = null,
) : AiRepository {

    override fun sendMessage(history: List<Message>): Flow<String> = channelFlow {
        val body = ClaudeRequest(
            model = model,
            maxTokens = maxTokens,
            system = systemPrompt,
            stream = true,
            messages = history
                .filter { it.role != Role.System }
                .map { msg ->
                    ClaudeMessage(
                        role = when (msg.role) {
                            Role.User -> "user"
                            Role.Assistant -> "assistant"
                            Role.System -> "user" // unreachable; filtered above
                        },
                        content = msg.content,
                    )
                },
        )

        client.preparePost("v1/messages") {
            accept(ContentType.Text.EventStream)
            setBody(body)
        }.execute { response ->
            if (!response.status.isSuccess()) {
                val errorBody = runCatching { response.bodyAsText() }.getOrNull().orEmpty()
                throw ClaudeApiException(
                    "Claude API ${response.status.value} ${response.status.description}: $errorBody"
                )
            }
            parseSseStream(response.bodyAsChannel())
        }
    }.flowOn(Dispatchers.Default)
    // ^ See GroqRepository for the rationale — same Ktor/Darwin
    // flow-invariant trap applies to Anthropic's streaming endpoint.

    /**
     * Drains the SSE byte channel one line at a time, sending a text
     * delta to the enclosing `channelFlow { }` for every
     * `content_block_delta` event.
     *
     * Exits when:
     *  - a `message_stop` event arrives (clean end-of-turn),
     *  - the channel closes without a stop event (server hung up),
     *  - an `error` event arrives (throws [ClaudeApiException]),
     *  - the collector cancels (propagates out).
     */
    private suspend fun SendChannel<String>.parseSseStream(
        channel: ByteReadChannel,
    ) {
        while (!channel.isClosedForRead) {
            // readUTF8Line is soft-deprecated in Ktor 3.4 in favour of the
            // kotlinx-io `Source.readLine()` flavours, but the replacements
            // aren't directly accessible from ByteReadChannel without extra
            // wrapping — and the SSE line-framing semantics here haven't
            // changed. Suppress until the Ktor API stabilises.
            @Suppress("DEPRECATION")
            val line = channel.readUTF8Line() ?: break

            // SSE is delimited by blank lines and `event:` / `id:` lines we
            // don't need — Claude's JSON payload carries its own `type`.
            if (!line.startsWith("data:")) continue
            val payload = line.substringAfter("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue

            val event = try {
                ClaudeJson.decodeFromString(StreamDelta.serializer(), payload)
            } catch (_: SerializationException) {
                // An unexpected event shape shouldn't kill the whole turn —
                // just drop it and keep reading.
                continue
            }

            when (event.type) {
                "content_block_delta" -> {
                    val text = event.delta?.text
                    if (!text.isNullOrEmpty()) send(text)
                }
                "message_stop" -> return
                "error" -> throw ClaudeApiException("Claude stream error: $payload")
                // message_start / content_block_start / content_block_stop /
                // message_delta / ping — intentionally ignored.
            }
        }
    }

    companion object {
        // Latest Claude Sonnet as of this lesson. Callers can override
        // via the [model] constructor param when Anthropic rev's the
        // naming; DTOs themselves aren't model-specific.
        const val DEFAULT_MODEL: String = "claude-sonnet-4-5"
        const val DEFAULT_MAX_TOKENS: Int = 1024

        /**
         * Convenience factory: builds a platform-appropriate [HttpClient]
         * via [httpClient] and wires it into a [ClaudeRepository].
         *
         * The returned repository owns the client — callers should drop
         * their reference when done so it can be GC'd (or, if you need
         * explicit shutdown, construct the client yourself and `close()`
         * it when the app tears down).
         */
        fun create(
            apiKey: String,
            model: String = DEFAULT_MODEL,
            maxTokens: Int = DEFAULT_MAX_TOKENS,
            systemPrompt: String? = null,
        ): ClaudeRepository = ClaudeRepository(
            client = claudeHttpClient(apiKey),
            model = model,
            maxTokens = maxTokens,
            systemPrompt = systemPrompt,
        )
    }
}

/** Signalled when Claude rejects the request or the stream emits an error event. */
class ClaudeApiException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
