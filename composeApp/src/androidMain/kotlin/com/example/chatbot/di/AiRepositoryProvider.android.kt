package com.example.chatbot.di

import com.example.chatbot.BuildConfig

internal actual fun groqApiKeyOrNull(): String? =
    BuildConfig.GROQ_API_KEY.takeIf { it.isNotBlank() }
