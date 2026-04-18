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
 * Platform-specific HttpClient factory.
 *
 * - Android: OkHttp engine (shares the app's existing HTTP stack)
 * - iOS:     Darwin engine (NSURLSession-backed, native transport)
 *
 * Both actuals delegate to [applyClaudeDefaults] so the *only* thing
 * each platform has to do is pick its engine — ContentNegotiation,
 * Logging, the Anthropic base URL, and the required auth / version
 * headers are all configured in common code.
 */
expect fun httpClient(apiKey: String): HttpClient

/** JSON config shared by the client and the SSE parser. */
internal val ClaudeJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

/**
 * Common configuration applied by every platform's [httpClient].
 *
 * - Installs ContentNegotiation with [ClaudeJson] so `setBody(dto)`
 *   and typed body reads just work.
 * - Installs Logging at HEADERS level — bodies are skipped on
 *   purpose (they contain the user's messages and the API key) so
 *   turning this on in a release build doesn't leak secrets.
 * - Sets [defaultRequest] so callers can use the relative path
 *   `v1/messages` and not repeat the base URL / auth headers on
 *   every call.
 */
internal fun HttpClientConfig<*>.applyClaudeDefaults(apiKey: String) {
    install(ContentNegotiation) {
        json(ClaudeJson)
    }
    install(Logging) {
        level = LogLevel.HEADERS
    }
    defaultRequest {
        url("https://api.anthropic.com/")
        header("x-api-key", apiKey)
        header("anthropic-version", "2023-06-01")
        contentType(ContentType.Application.Json)
    }
}
