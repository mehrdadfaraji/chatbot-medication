package com.example.chatbot.di

import com.example.chatbot.data.AiRouter
import com.example.chatbot.data.FakeAiRepository
import com.example.chatbot.data.GroqRepository
import com.example.chatbot.data.OnDeviceRepository
import com.example.chatbot.data.connectivity.ConnectivityObserver
import com.example.chatbot.data.createOnDeviceRepository
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.ModelLoadState
import com.example.chatbot.medication.data.remote.HealthParserRepository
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
 * Returning `false` routes [provideAiRouter] to an online-only build
 * of the router (no crash, no stub throw) — useful for a platform
 * where the .bin hasn't been dropped into `/model/` yet.
 */
internal expect fun isOnDeviceAvailable(): Boolean

/**
 * Builds the [AiRouter] the app uses at runtime, wiring in both
 * backends and live connectivity.
 *
 *  - Online side: [GroqRepository] when a key is configured, else
 *    [FakeAiRepository]. (Fake exists so a fresh clone still boots.)
 *  - Offline side: [OnDeviceRepository] when the platform has MediaPipe
 *    wired up _and_ the `.bin` is bundled. Otherwise `null`, which
 *    makes the router a simple pass-through to the online side.
 *  - Connectivity: a single [ConnectivityObserver] instance — created
 *    at call site (App.kt) so we register exactly one OS listener.
 *
 * The [onlineLabel] / [offlineLabel] baked into the router are what
 * the chip renders. We pick them from the actual concrete repo we
 * built, so "Online · Fake" shows up on a clone without a Groq key —
 * no pretending.
 */
fun provideAiRouter(connectivity: ConnectivityObserver): AiRouter {
    val key = groqApiKeyOrNull()
    val online: AiRepository
    val onlineLabel: String
    if (key.isNullOrBlank()) {
        online = FakeAiRepository()
        onlineLabel = "Fake"
    } else {
        online = GroqRepository.create(apiKey = key)
        onlineLabel = "Groq"
    }

    val offline: OnDeviceRepository? =
        if (isOnDeviceAvailable()) createOnDeviceRepository() else null

    return AiRouter(
        online = online,
        offline = offline,
        connectivity = connectivity,
        onlineLabel = onlineLabel,
        offlineLabel = "On-device",
    )
}

/**
 * Builds the [HealthParserRepository] used by the medication-alarm
 * app's "Add via AI" screen.
 *
 * The parser is intentionally online-only in v1: it needs reliable
 * structured-JSON output with intent classification, which the
 * bundled Gemma 2B INT4 isn't sized to guarantee. So we build a
 * *dedicated* [GroqRepository] pinned at `temperature = 0.1` and
 * `max_tokens = 500` and hand it to the parser — separate from the
 * chat feature's [AiRouter] instance, which is tuned for
 * open-ended streaming conversation.
 *
 * `max_tokens = 500` (up from 400 in v1) gives the appointment
 * payload a little more headroom; JSON is still small enough that
 * p95 latency stays under two seconds.
 *
 * When no Groq key is configured we still hand back a working
 * repository, just backed by [FakeAiRepository]. The parser's
 * decoder will fall through to
 * [com.example.chatbot.medication.data.remote.ParseResult.ParseError]
 * on the non-JSON echo, and the AI screen shows a "couldn't
 * understand" chat bubble — the app stays boot-able without a key.
 */
fun provideHealthParser(): HealthParserRepository {
    val key = groqApiKeyOrNull()
    val backend: AiRepository = if (key.isNullOrBlank()) {
        FakeAiRepository()
    } else {
        GroqRepository.create(
            apiKey = key,
            temperature = 0.1,
            maxTokens = 500,
            // System prompt is injected per-call (see
            // HealthParserRepository) so `{TODAY}` stays fresh
            // across midnight without rebuilding the HttpClient.
            systemPrompt = null,
        )
    }
    return HealthParserRepository(backend)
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
 *  - For [AiRouter] this is the routed on-device load state.
 *  - For a raw [OnDeviceRepository] this is its own `loadState`.
 *  - For any other implementation it's a constant
 *    [ModelLoadState.Ready].
 */
val AiRepository.modelLoadStateOrReady: StateFlow<ModelLoadState>
    get() = (this as? AiRouter)?.modelLoadState
        ?: (this as? OnDeviceRepository)?.loadState
        ?: AlwaysReady
