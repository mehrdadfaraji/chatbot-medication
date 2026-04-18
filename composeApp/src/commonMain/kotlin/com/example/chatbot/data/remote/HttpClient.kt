package com.example.chatbot.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Platform-agnostic HttpClient factory.
 *
 * Each platform's [actual] only has to pick its engine:
 * - Android → OkHttp (piggy-backs on the app's existing HTTP stack)
 * - iOS     → Darwin (NSURLSession-backed native transport)
 *
 * Everything else — ContentNegotiation, logging, per-provider base
 * URLs, auth headers — is applied via a config block in common code
 * (see [applyClaudeDefaults], [applyGroqDefaults]). Adding a new
 * provider is a new `apply…Defaults` block + a thin convenience
 * factory; no platform code needs to change.
 */
internal expect fun platformHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient

// -----------------------------------------------------------------------------
// Shared JSON config. One instance per provider for clarity, but in practice
// they are identical — Ktor's SSE parser doesn't care who's on the wire.
// -----------------------------------------------------------------------------

/** JSON config used by the Anthropic client and the Claude SSE parser. */
internal val ClaudeJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

/** JSON config used by the Groq (OpenAI-compatible) client and SSE parser. */
internal val GroqJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

// -----------------------------------------------------------------------------
// Per-provider convenience factories. These are what repositories call.
// -----------------------------------------------------------------------------

/** Builds a Ktor client pre-configured to talk to Anthropic's Messages API. */
fun claudeHttpClient(apiKey: String): HttpClient =
    platformHttpClient { applyClaudeDefaults(apiKey) }

/** Builds a Ktor client pre-configured to talk to Groq's chat-completions API. */
fun groqHttpClient(apiKey: String): HttpClient =
    platformHttpClient { applyGroqDefaults(apiKey) }

// -----------------------------------------------------------------------------
// Provider-specific config blocks.
//
// Both install the *same* ContentNegotiation + Logging stack and differ
// only in (a) base URL, (b) auth header shape, and (c) any required
// version headers. Logging is pinned at HEADERS so turning it on in
// release doesn't leak the API key or the user's prompts.
// -----------------------------------------------------------------------------

internal fun HttpClientConfig<*>.applyClaudeDefaults(apiKey: String) {
    install(ContentNegotiation) { json(ClaudeJson) }
    install(Logging) { level = LogLevel.HEADERS }
    defaultRequest {
        url("https://api.anthropic.com/")
        header("x-api-key", apiKey)
        header("anthropic-version", "2023-06-01")
        contentType(ContentType.Application.Json)
    }
}

internal fun HttpClientConfig<*>.applyGroqDefaults(apiKey: String) {
    install(ContentNegotiation) { json(GroqJson) }
    install(Logging) { level = LogLevel.HEADERS }
    defaultRequest {
        // Groq's OpenAI-compatible endpoint; `openai/v1/` is mandatory,
        // not a versioning placeholder. Repository code calls
        // `preparePost("openai/v1/chat/completions")` against this base.
        url("https://api.groq.com/")
        header("Authorization", "Bearer $apiKey")
        contentType(ContentType.Application.Json)
    }
}
