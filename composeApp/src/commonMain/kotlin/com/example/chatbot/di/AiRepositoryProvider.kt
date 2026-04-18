package com.example.chatbot.di

import com.example.chatbot.data.FakeAiRepository
import com.example.chatbot.data.GroqRepository
import com.example.chatbot.data.OnDeviceRepository
import com.example.chatbot.data.createOnDeviceRepository
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.ModelLoadState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
 * Whether the current platform has a working [OnDeviceRepository]
 * implementation wired up (MediaPipe SDK + bundled model).
 *
 * Returning `false` — as iOS does until the Swift bridge lands —
 * routes [provideAiRepository] to the cloud path instead of the stub
 * that would otherwise throw on first message.
 */
internal expect fun isOnDeviceAvailable(): Boolean

/**
 * Master switch for Lesson 5. Flip to `false` to keep using the cloud
 * (Groq) path even when the on-device SDK is wired up — useful for
 * A/B comparisons, benchmarks, or "is the network the bottleneck?"
 * debugging.
 *
 * Kept as a top-level `const` so the Kotlin compiler can dead-code
 * away the branch we don't pick in release builds.
 */
private const val PREFER_ON_DEVICE: Boolean = true

/**
 * Returns the repository the app should use at runtime.
 *
 * Priority order:
 *  1. [OnDeviceRepository] — if the platform has it wired and
 *     [PREFER_ON_DEVICE] is on. Fully offline, private, free.
 *  2. [GroqRepository] — cloud fallback when a `groq.api.key` is
 *     configured. Good for platforms we haven't finished on-device
 *     integration on (e.g. iOS pre-pod-install), or when on-device
 *     gets disabled for a perf test.
 *  3. [FakeAiRepository] — last-resort canned replies so a fresh
 *     clone with no key and no model still boots.
 */
fun provideAiRepository(): AiRepository {
    if (PREFER_ON_DEVICE && isOnDeviceAvailable()) {
        return createOnDeviceRepository()
    }
    val key = groqApiKeyOrNull()
    return if (key.isNullOrBlank()) {
        FakeAiRepository()
    } else {
        GroqRepository.create(apiKey = key)
    }
}

/**
 * Constant [ModelLoadState.Ready] surface used by every repository
 * that doesn't actually have a load phase (cloud, fake). Exposing it
 * via the same [StateFlow] API that [OnDeviceRepository] uses means
 * the ViewModel + UI can treat every repo uniformly — no `?:` checks,
 * no `if (isOnDevice)` branches in the composable layer.
 */
private val AlwaysReady: StateFlow<ModelLoadState> =
    MutableStateFlow<ModelLoadState>(ModelLoadState.Ready).asStateFlow()

/**
 * Returns the lifecycle of [this] repository's underlying model.
 * For on-device this is the real [OnDeviceRepository.loadState]; for
 * every other implementation it's a constant [ModelLoadState.Ready].
 */
val AiRepository.modelLoadStateOrReady: StateFlow<ModelLoadState>
    get() = (this as? OnDeviceRepository)?.loadState ?: AlwaysReady
