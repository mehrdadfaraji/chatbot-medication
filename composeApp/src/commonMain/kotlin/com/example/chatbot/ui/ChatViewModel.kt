package com.example.chatbot.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.data.AiBackend
import com.example.chatbot.data.FakeAiRepository
import com.example.chatbot.data.UserBackendPreference
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import com.example.chatbot.domain.Role
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the chat's message list and streams assistant replies from an
 * [AiRepository]. Today the default is [FakeAiRepository]; Lesson 4
 * swaps it for the real Ktor-backed implementation without touching
 * this class.
 *
 * Exposes two observable streams:
 *
 *  - [messages]  — the confirmed, committed list of user and assistant
 *                  turns. During streaming, the latest assistant
 *                  message grows in place as tokens arrive.
 *  - [state]     — transient per-turn UI signal. Cycles:
 *                  `Idle → Loading → Streaming(partial) → Idle` on
 *                  success, or terminates in `Error` on failure.
 *
 * ### Streaming strategy
 *
 * When the user sends a turn we immediately append the user message
 * and flip [state] to [ChatUiState.Loading] — no assistant placeholder
 * is created yet, so the UI can render a clean typing indicator with
 * nothing behind it. On the **first** token we append a new assistant
 * message; subsequent tokens mutate its `content` in place.
 *
 * ### Cancellation
 *
 * Only one assistant stream is in flight at a time. If the user fires
 * another turn before the current reply finishes, [streamingJob] is
 * cancelled first. The cancelled coroutine deliberately does **not**
 * touch [state] — the new turn has already set [state] back to
 * [ChatUiState.Loading], and we don't want a racing reset to overwrite
 * it. The partial assistant bubble from the interrupted turn (if any)
 * stays in the transcript as a record of what was cut off.
 */
@OptIn(ExperimentalUuidApi::class)
class ChatViewModel(
    private val repository: AiRepository = FakeAiRepository(),
    /**
     * Lifecycle of the underlying model. For remote backends (Groq,
     * Fake) this is a permanently-`Ready` constant; for on-device it
     * reflects the MediaPipe load state and lets the UI draw a
     * one-time "Loading Gemma 2B…" affordance.
     */
    val modelLoadState: StateFlow<ModelLoadState> =
        MutableStateFlow<ModelLoadState>(ModelLoadState.Ready).asStateFlow(),
    /**
     * Which backend the router will hit on the next turn. This is a
     * plain [Flow] in the constructor so tests can pass `emptyFlow()`
     * without manufacturing a ConnectivityObserver, and so non-router
     * callers (the Fake, the raw Groq repo) don't have to fabricate a
     * dummy StateFlow either. We `stateIn` it here, seeded with
     * [defaultBackend], so the UI gets a non-null chip value
     * synchronously on first composition.
     */
    activeBackend: Flow<AiBackend> = emptyFlow(),
    defaultBackend: AiBackend = AiBackend.Online(label = "Online"),
    /**
     * User's explicit override for backend selection. `Auto` (the
     * default) means "follow connectivity"; `Online` / `Offline` force
     * the choice. The VM just surfaces this flow to the UI and
     * forwards mutations via [setBackendPreference] — the real state
     * lives in [com.example.chatbot.data.AiRouter].
     */
    val backendPreference: StateFlow<UserBackendPreference> =
        MutableStateFlow(UserBackendPreference.Auto).asStateFlow(),
    /**
     * Hook the View passes a new preference through. Default is a
     * no-op so tests / previews without a router still compose.
     */
    private val onSetBackendPreference: (UserBackendPreference) -> Unit = {},
) : ViewModel() {

    /**
     * One-line state collection the chip observes. We use
     * [SharingStarted.Eagerly] so the Groq/on-device switch decision
     * is always current — even while the user is idle — and so the
     * very first recomposition renders the correct label instead of
     * the seed.
     */
    val activeBackend: StateFlow<AiBackend> = activeBackend.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = defaultBackend,
    )

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _state = MutableStateFlow<ChatUiState>(ChatUiState.Idle)
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var streamingJob: Job? = null

    /** UI entry point for flipping the segmented selector. */
    fun setBackendPreference(value: UserBackendPreference) {
        onSetBackendPreference(value)
    }

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        streamingJob?.cancel()

        val userMsg = newMessage(Role.User, trimmed)
        val historyWithUser = _messages.value + userMsg
        _messages.value = historyWithUser
        _state.value = ChatUiState.Loading

        streamingJob = viewModelScope.launch {
            val buffer = StringBuilder()
            var assistantId: String? = null

            try {
                repository.sendMessage(historyWithUser).collect { delta ->
                    buffer.append(delta)

                    val id = assistantId
                    if (id == null) {
                        val newId = Uuid.random().toString()
                        assistantId = newId
                        _messages.update {
                            it + Message(
                                id = newId,
                                role = Role.Assistant,
                                content = delta,
                                createdAt = Clock.System.now().toEpochMilliseconds(),
                            )
                        }
                    } else {
                        _messages.update { list ->
                            list.map { m ->
                                if (m.id == id) m.copy(content = m.content + delta) else m
                            }
                        }
                    }

                    _state.value = ChatUiState.Streaming(buffer.toString())
                }
                _state.value = ChatUiState.Idle
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Throwable) {
                _state.value = ChatUiState.Error(
                    message = e.message ?: "Something went wrong.",
                    cause = e,
                )
            }
        }
    }

    private fun newMessage(role: Role, content: String): Message = Message(
        id = Uuid.random().toString(),
        role = role,
        content = content,
        createdAt = Clock.System.now().toEpochMilliseconds(),
    )
}
