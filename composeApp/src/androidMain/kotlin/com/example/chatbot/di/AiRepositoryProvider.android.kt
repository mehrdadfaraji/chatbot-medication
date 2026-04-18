package com.example.chatbot.di

import com.example.chatbot.BuildConfig

internal actual fun groqApiKeyOrNull(): String? =
    BuildConfig.GROQ_API_KEY.takeIf { it.isNotBlank() }

/**
 * Android has the MediaPipe SDK (`tasks-genai`) + the Gemma `.bin`
 * packaged from the gitignored `/model/` directory. Unless we ever
 * build a flavour that excludes the asset, on-device is always an
 * option here; leaving the asset-presence check to MediaPipe means
 * we still get a clean [com.example.chatbot.domain.ModelLoadState.Failed]
 * state in the UI instead of silently mis-routing to Groq.
 */
internal actual fun isOnDeviceAvailable(): Boolean = true
