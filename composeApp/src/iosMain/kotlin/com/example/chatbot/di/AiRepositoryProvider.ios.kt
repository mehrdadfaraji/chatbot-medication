package com.example.chatbot.di

import com.example.chatbot.Secrets

internal actual fun groqApiKeyOrNull(): String? =
    Secrets.GROQ_API_KEY.takeIf { it.isNotBlank() }

/**
 * iOS will flip this to `true` once the Podfile + Swift bridge land
 * (see `OnDeviceRepository.ios.kt`). Until then the `actual class` is
 * a throwing stub, so we keep the cloud path until the wiring works.
 */
internal actual fun isOnDeviceAvailable(): Boolean = false
