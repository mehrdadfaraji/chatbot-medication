package com.example.chatbot.di

import com.example.chatbot.data.FakeAiRepository
import com.example.chatbot.data.GroqRepository
import com.example.chatbot.domain.AiRepository

/**
 * Platform-specific entry point that resolves the Groq API key from
 * that platform's secrets mechanism:
 *
 * - Android: `BuildConfig.GROQ_API_KEY` (populated from
 *   `local.properties` by `composeApp/build.gradle.kts`).
 * - iOS: `Secrets.GROQ_API_KEY` from a generated Kotlin file
 *   (`composeApp/build/generated/iosSecrets/kotlin/…/Secrets.kt`,
 *   also sourced from `local.properties`).
 *
 * Returns `null` (or an empty string, treated as null) when no key is
 * configured — a fresh clone without a populated `local.properties`
 * still builds and runs, just against the fake.
 */
internal expect fun groqApiKeyOrNull(): String?

/**
 * Returns the repository the app should use at runtime.
 *
 * Design: the decision between real and fake lives in common code so
 * each platform's `actual` does only one thing — expose its raw key.
 * That also gives us a clean path to add a settings toggle later
 * ("Use offline mode") without touching platform files.
 *
 * When `groq.api.key` is missing from `local.properties`, this falls
 * back to [FakeAiRepository] so a freshly-cloned repo still runs.
 */
fun provideAiRepository(): AiRepository {
    val key = groqApiKeyOrNull()
    return if (key.isNullOrBlank()) {
        FakeAiRepository()
    } else {
        GroqRepository.create(apiKey = key)
    }
}
