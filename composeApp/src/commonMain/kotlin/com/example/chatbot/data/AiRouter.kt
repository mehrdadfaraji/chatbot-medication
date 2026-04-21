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
 * each turn.
 *
 * ### Why this class exists
 *
 * The whole series was designed so this lesson is small: both
 * underlying repos already implement [AiRepository] and stream
 * `Flow<String>`, so from the ViewModel's perspective "the router"
 * _is_ the repository — one more [AiRepository] instance it collects
 * tokens from.
 *
 * ### Routing policy
 *
 * Routing is the product of two signals:
 *
 *  1. [ConnectivityObserver.isOnline] — system truth, read live.
 *  2. [preference] — user intent, settable via [setPreference]:
 *       - [UserBackendPreference.Auto]: follow connectivity (original
 *         "reactive switching" demo behaviour).
 *       - [UserBackendPreference.Online]: force online even on airplane
 *         mode. The user will see Groq's network error in that case —
 *         that's their choice.
 *       - [UserBackendPreference.Offline]: force on-device even on
 *         Wi-Fi, so you can show off Gemma without unplugging the
 *         network. Falls back to online if [offline] is `null` or its
 *         load state is [ModelLoadState.Failed].
 *
 * We check both signals at the start of each `sendMessage` call, not
 * in between tokens. Rationale:
 *
 *  - A single reply is a single commit. If wifi drops halfway through
 *    a Groq stream, we let Ktor raise the error and surface it in the
 *    UI instead of trying to transparently swap to on-device mid-turn
 *    (which would splice two different models' outputs together —
 *    weird, and the user can't un-confuse the assistant bubble).
 *  - The _next_ turn will see the new state and route accordingly.
 *
 * If [offline] is `null` (the platform doesn't have an on-device SDK
 * wired up, or the model `.bin` isn't bundled), we always delegate to
 * [online] — the router is effectively a no-op in that build. The UI
 * still gets a correct `isOnline` signal for the chip, and the
 * preference selector can still render (the Offline segment just
 * transparently falls through to online).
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
 * Convenience flow that combines connectivity + load state +
 * [preference] into a single [AiBackend] value. The status chip reads
 * it to render "Online · Groq" or "Offline · On-device" with the
 * matching colour, and it flips automatically when any input changes.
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

    private val _preference = MutableStateFlow(UserBackendPreference.Auto)

    /**
     * User intent. `Auto` (default) means "follow connectivity"; the
     * other two values override routing regardless of wifi state.
     * Collected by [activeBackend] so the chip reflects the forced
     * choice immediately, without waiting for a turn to send.
     */
    val preference: StateFlow<UserBackendPreference> = _preference.asStateFlow()

    fun setPreference(value: UserBackendPreference) {
        _preference.value = value
    }

    /**
     * Derived flow of which backend a new turn would hit right now.
     * Recomputed whenever connectivity, load state, or user preference
     * changes — so the chip stays correct as the user flips the
     * selector, as the model warms up, or as the network drops.
     */
    val activeBackend: Flow<AiBackend> = combine(
        isOnline,
        modelLoadState,
        preference,
    ) { online, load, pref ->
        resolveBackend(onlineAvailable = online, loadState = load, preference = pref)
    }

    override fun sendMessage(history: List<Message>): Flow<String> {
        val backend = resolveBackend(
            onlineAvailable = isOnline.value,
            loadState = modelLoadState.value,
            preference = _preference.value,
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
        preference: UserBackendPreference,
    ): AiBackend {
        // No on-device repo at all → we're always online, regardless
        // of what the user asked for. The selector's "Offline" segment
        // silently falls through to this branch rather than surfacing
        // a fake route-is-broken error.
        if (offline == null) return AiBackend.Online(onlineLabel)

        val offlineFailed = loadState is ModelLoadState.Failed

        return when (preference) {
            // Force online: user asked for it, they get it — including
            // the network error if they've also killed wifi. Letting
            // that failure surface is the right call (honest UX over
            // "helpful" second-guessing).
            UserBackendPreference.Online -> AiBackend.Online(onlineLabel)

            // Force offline: respect the ask unless the model
            // literally can't serve (load failed). In the Loading /
            // NotLoaded state we still route here — the on-device repo
            // will wait on its Deferred and then stream, and the UI
            // banner already covers the wait.
            UserBackendPreference.Offline ->
                if (offlineFailed) AiBackend.Online(onlineLabel)
                else AiBackend.Offline(offlineLabel)

            // Auto: the original reactive-switching logic. Prefer
            // online when the network is up; fall back to offline when
            // it isn't; escape to online if offline has failed to load
            // (better to surface a cloud error than silently hang).
            UserBackendPreference.Auto -> when {
                onlineAvailable -> AiBackend.Online(onlineLabel)
                offlineFailed -> AiBackend.Online(onlineLabel)
                else -> AiBackend.Offline(offlineLabel)
            }
        }
    }
}

/**
 * User-facing override for which backend the router should pick.
 * Independent of the system's connectivity state — see
 * [AiRouter.resolveBackend] for the interaction.
 */
enum class UserBackendPreference {
    /** Follow [ConnectivityObserver.isOnline]. Default. */
    Auto,

    /** Always use the online backend, even if offline. */
    Online,

    /** Always use the on-device backend, even if the network is up. */
    Offline,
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
