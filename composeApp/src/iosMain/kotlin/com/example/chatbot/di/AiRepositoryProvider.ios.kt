package com.example.chatbot.di

import com.example.chatbot.Secrets
import com.example.chatbot.data.GemmaBridgeHolder

internal actual fun groqApiKeyOrNull(): String? =
    Secrets.GROQ_API_KEY.takeIf { it.isNotBlank() }

/**
 * On iOS, on-device inference is only available once the Swift app
 * has registered a [GemmaBridge] via [GemmaBridgeHolder]. If the
 * bundle is missing the model file or MediaPipe failed to initialise,
 * iosApp simply skips the registration and we gracefully fall back to
 * the Groq (or Fake) cloud path instead of crashing on startup.
 */
internal actual fun isOnDeviceAvailable(): Boolean =
    GemmaBridgeHolder.bridge != null
