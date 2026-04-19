package com.example.chatbot.data

import com.example.chatbot.data.connectivity.ConnectivityObserver
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Transparent adapter that picks between an [online] repository
 * (Groq / cloud) and an [offline] repository (on-device Gemma) on
 * each turn based on [ConnectivityObserver.isOnline].
 *
 * ### Why this class exists
 *
 * The whole series was designed so this lesson is small: both
 * underlying repos already implement [AiRepository] and stream
 * `Flow<String>`, so from the ViewModel's perspective "the router"
 * _is_ the repository — one more [AiRepository] instance it collects
 * tokens from.
 *
 * ### Switching policy
 *
 * We check `connectivity.isOnline.value` at the start of each
 * `sendMessage` call, not in between tokens. Rationale:
 *
 *  - A single reply is a single commit. If wifi drops halfway through
 *    a Groq stream, we let Ktor raise the error and surface it in the
 *    UI instead of trying to transparently swap to on-device mid-turn
 *    (which would splice two different models' outputs together —
 *    weird, and the user can't un-confuse the assistant bubble).
 *  - The _next_ turn will see the new connectivity and route
 *    accordingly. That's the "reactive switching" demo the lesson
 *    calls out.
 *
 * If [offline] is `null` (the platform doesn't have an on-device SDK
 * wired up, or the model `.bin` isn't bundled), we always delegate to
 * [online] — the router is effectively a no-op in that build. The UI
 * still gets a correct `isOnline` signal for the chip.
 *
 * ### Load state pass-through
 *
 * The router exposes [modelLoadState] so the UI can show the
 * "Loading Gemma 2B…" banner on first use of the offline repo. For
 * platforms without on-device, it's a constant [ModelLoadState.Ready]
 * so the same UI code renders nothing extra.
 *
 * ### [activeBackend]
 *
 * Convenience flow that combines connectivity + configuration into a
 * single [AiBackend] value. The status chip reads it to render
 * "Online · Groq" or "Offline · On-device" with the matching colour,
 * and it flips automatically when either input changes.
 */
class AiRouter(
    private val online: AiRepository,
    private val offline: OnDeviceRepository?,
    connectivity: ConnectivityObserver,
    private val onlineLabel: String,
    private val offlineLabel: String,
) : AiRepository {

    val isOnline: StateFlow<Boolean> = connectivity.isOnline

    val modelLoadState: StateFlow<ModelLoadState> =
        offline?.loadState
            ?: MutableStateFlow<ModelLoadState>(ModelLoadState.Ready).asStateFlow()

    /**
     * Derived flow of which backend a new turn would hit right now.
     * Collected by [Flow.combine] over connectivity + offline load
     * state so the chip stays correct while the model is still warming
     * up (we show the online label until offline is actually [Ready],
     * otherwise the chip would lie during the first ~2 seconds after
     * cold launch).
     */
    val activeBackend: Flow<AiBackend> = combine(
        isOnline,
        modelLoadState,
    ) { online, load ->
        resolveBackend(onlineAvailable = online, loadState = load)
    }

    override fun sendMessage(history: List<Message>): Flow<String> {
        val backend = resolveBackend(
            onlineAvailable = isOnline.value,
            loadState = modelLoadState.value,
        )
        val repo = when (backend) {
            is AiBackend.Online -> online
            is AiBackend.Offline -> offline ?: online
        }
        return repo.sendMessage(history)
    }

    private fun resolveBackend(
        onlineAvailable: Boolean,
        loadState: ModelLoadState,
    ): AiBackend {
        // No on-device repo at all → we're always online.
        if (offline == null) return AiBackend.Online(onlineLabel)

        // Offline repo exists but still warming up → prefer online
        // while we can; otherwise fall back to offline and let it
        // surface its own "still loading" error to the UI.
        val offlineReady = loadState is ModelLoadState.Ready
        val offlineFailed = loadState is ModelLoadState.Failed

        return when {
            onlineAvailable -> AiBackend.Online(onlineLabel)
            offlineFailed -> AiBackend.Online(onlineLabel)
            offlineReady || loadState is ModelLoadState.Loading ||
                loadState is ModelLoadState.NotLoaded ->
                AiBackend.Offline(offlineLabel)
            else -> AiBackend.Online(onlineLabel)
        }
    }
}

/**
 * Tagged union the UI uses to render the status chip. Carrying the
 * label in the value means the router is the single source of truth
 * for backend naming — the chip just switches on `is Online`/`is Offline`.
 */
sealed interface AiBackend {
    val label: String

    data class Online(override val label: String) : AiBackend
    data class Offline(override val label: String) : AiBackend
}
