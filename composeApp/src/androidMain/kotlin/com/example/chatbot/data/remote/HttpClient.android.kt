package com.example.chatbot.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

actual fun httpClient(apiKey: String): HttpClient = HttpClient(OkHttp) {
    applyClaudeDefaults(apiKey)
}
