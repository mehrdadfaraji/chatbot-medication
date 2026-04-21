package com.example.chatbot.data

import com.example.chatbot.data.remote.GroqJson
import com.example.chatbot.data.remote.groqHttpClient
import com.example.chatbot.data.remote.dto.GroqMessage
import com.example.chatbot.data.remote.dto.GroqRequest
import com.example.chatbot.data.remote.dto.GroqStreamChunk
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
 * Real [AiRepository] that calls Groq Cloud's chat-completions endpoint
 * and streams assistant text back via Server-Sent Events.
 *
 * Groq speaks the OpenAI dialect, so the DTOs and wire framing are
 * different from [ClaudeRepository]:
 *
 * ```
 * data: {"id":"…","choices":[{"index":0,"delta":{"role":"assistant","content":""},"finish_reason":null}]}
 *
 * data: {"id":"…","choices":[{"index":0,"delta":{"content":"Hello"},"finish_reason":null}]}
 *
 * data: {"id":"…","choices":[{"index":0,"delta":{},"finish_reason":"stop"}]}
 *
 * data: [DONE]
 * ```
 *
 * Key deltas live at `choices[0].delta.content`. A chunk with
 * `finish_reason != null` is the final content-bearing message for
 * that choice (delta is usually empty here). The stream then closes
 * with the literal `data: [DONE]` sentinel — there is no
 * `message_stop` event like Anthropic sends.
 *
 * ### Streaming contract
 *
 * [AiRepository.sendMessage] emits **text deltas** (not cumulative
 * strings). We emit one string per incoming `choices[0].delta.content`
 * that is non-empty, so a caller that just concatenates emissions
 * reconstructs the full assistant reply.
 *
 * ### Cancellation, errors — same story as ClaudeRepository
 *
 * See that class's KDoc; the mechanics (cancellation-through-suspend,
 * per-event JSON decode skip, non-2xx → [GroqApiException]) are
 * identical.
 */
class GroqRepository(
    private val client: HttpClient,
    private val model: String = DEFAULT_MODEL,
    private val maxTokens: Int? = DEFAULT_MAX_TOKENS,
    private val temperature: Double? = null,
    private val systemPrompt: String? = null,
) : AiRepository {

    override fun sendMessage(history: List<Message>): Flow<String> = channelFlow {
        val body = GroqRequest(
            model = model,
            stream = true,
            maxTokens = maxTokens,
            temperature = temperature,
            messages = buildList {
                // Groq puts the system prompt in the messages array, not
                // as a top-level field like Anthropic does.
                systemPrompt?.takeIf { it.isNotBlank() }?.let {
                    add(GroqMessage(role = "system", content = it))
                }
                history.forEach { msg ->
                    add(
                        GroqMessage(
                            role = when (msg.role) {
                                Role.System -> "system"
                                Role.User -> "user"
                                Role.Assistant -> "assistant"
                            },
                            content = msg.content,
                        ),
                    )
                }
            },
        )

        client.preparePost("openai/v1/chat/completions") {
            accept(ContentType.Text.EventStream)
            setBody(body)
        }.execute { response ->
            if (!response.status.isSuccess()) {
                val errorBody = runCatching { response.bodyAsText() }.getOrNull().orEmpty()
                throw GroqApiException(
                    "Groq API ${response.status.value} ${response.status.description}: $errorBody",
                )
            }
            parseSseStream(response.bodyAsChannel())
        }
    }.flowOn(Dispatchers.Default)
    // ^ `channelFlow` + `flowOn(Default)` — the combo needed on iOS.
    //
    // Ktor's Darwin engine reads the response body on its own internal
    // dispatcher (Dispatchers.IO). An earlier version of this file used
    // a bare `flow { ... emit(text) }.flowOn(Default)`; that fixed the
    // original "collected in Main, emitted in IO" case but broke again
    // once Ktor started dispatching its body reads across contexts,
    // because `flow { emit }` insists emission happen on the _same_
    // context the flow block was started on. The Ktor execute block
    // transparently hops to IO for `readUTF8Line` and the next emit
    // then fails the invariant — the exact crash "collected in
    // DarwinGlobalQueueDispatcher, emitted in Dispatchers.IO" we saw
    // after adding AiRouter.
    //
    // `channelFlow` is the right primitive here: its `send()` is
    // thread/dispatcher-agnostic (channels are internally synchronized),
    // so Ktor can switch contexts freely inside the body block and we
    // just keep pushing deltas through the channel. The outer
    // `flowOn(Default)` still pins the producer coroutine to a
    // background dispatcher so network work never touches Main; it's
    // the "Ktor runs somewhere reasonable" knob, not the "emit safely"
    // knob.
    //
    // We use Dispatchers.Default (not IO) because IO is still marked
    // `internal` in the common-code surface of kotlinx-coroutines 1.10.
    // For a single streaming HTTP call, Default is perfectly adequate.

    /**
     * Drains the SSE channel, emitting the `content` field of each
     * `choices[0].delta` that carries non-empty text.
     *
     * Exits when:
     *  - we read the literal `[DONE]` payload (Groq's terminator),
     *  - the channel closes without a terminator (server hung up),
     *  - a `finish_reason` arrives that looks like an error (e.g.
     *    `content_filter`) — we return normally and let the caller's
     *    buffer be whatever we've collected so far,
     *  - the collector cancels.
     */
    private suspend fun SendChannel<String>.parseSseStream(
        channel: ByteReadChannel,
    ) {
        while (!channel.isClosedForRead) {
            // Same deprecation note as ClaudeRepository — SSE framing
            // semantics are unchanged; suppress until Ktor stabilises
            // its kotlinx-io replacement.
            @Suppress("DEPRECATION")
            val line = channel.readUTF8Line() ?: break

            if (!line.startsWith("data:")) continue
            val payload = line.substringAfter("data:").trim()
            if (payload.isEmpty()) continue
            if (payload == "[DONE]") return

            val chunk = try {
                GroqJson.decodeFromString(GroqStreamChunk.serializer(), payload)
            } catch (_: SerializationException) {
                // A shape we don't recognise shouldn't tear down the
                // whole turn — just drop this line.
                continue
            }

            val choice = chunk.choices.firstOrNull() ?: continue
            val text = choice.delta?.content
            if (!text.isNullOrEmpty()) send(text)

            // `finish_reason` = "stop" / "length" / "content_filter" / …
            // arrives on the final chunk with an (often empty) delta.
            // We rely on `[DONE]` as the true terminator, so we don't
            // return on finish_reason — that way a stray empty-delta
            // chunk in the middle of a stream can't truncate us early.
        }
    }

    companion object {
        /**
         * Default model. `llama-3.1-8b-instant` is Groq's cheapest
         * fast tier — perfect for demo / CI. Override via the [model]
         * constructor param for `llama-3.3-70b-versatile` (flagship)
         * or any other Groq-hosted model.
         */
        const val DEFAULT_MODEL: String = "llama-3.1-8b-instant"
        const val DEFAULT_MAX_TOKENS: Int = 1024

        /**
         * Convenience factory: builds a platform-appropriate
         * [HttpClient] via [groqHttpClient] and wires it into a
         * [GroqRepository]. The returned repository owns the client.
         */
        fun create(
            apiKey: String,
            model: String = DEFAULT_MODEL,
            maxTokens: Int? = DEFAULT_MAX_TOKENS,
            temperature: Double? = null,
            systemPrompt: String? = null,
        ): GroqRepository = GroqRepository(
            client = groqHttpClient(apiKey),
            model = model,
            maxTokens = maxTokens,
            temperature = temperature,
            systemPrompt = systemPrompt,
        )
    }
}

/** Signalled when Groq rejects the request or the stream emits an error. */
class GroqApiException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
