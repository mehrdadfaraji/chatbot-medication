package com.example.chatbot.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun httpClient(apiKey: String): HttpClient = HttpClient(Darwin) {
    applyClaudeDefaults(apiKey)
}
