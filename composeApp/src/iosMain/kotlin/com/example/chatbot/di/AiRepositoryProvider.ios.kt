package com.example.chatbot.di

import com.example.chatbot.Secrets

internal actual fun groqApiKeyOrNull(): String? =
    Secrets.GROQ_API_KEY.takeIf { it.isNotBlank() }
