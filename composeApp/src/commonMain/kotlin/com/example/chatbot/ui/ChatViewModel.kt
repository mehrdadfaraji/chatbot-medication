package com.example.chatbot.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.data.FakeAiRepository
import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.Role
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the chat's message list and streams assistant replies from an
 * [AiRepository]. Today the default is [FakeAiRepository]; Lesson 4
 * swaps it for the real Ktor-backed implementation without touching
 * this class.
 *
 * Streaming strategy: when the user sends a turn we immediately append
 * the user message plus an empty assistant placeholder, then collect
 * the repository's `Flow<String>` and append each delta onto that
 * placeholder's content. This drives a live, growing bubble in the UI
 * without any new state type.
 *
 * Cancellation: only one assistant stream is in flight at a time. If
 * the user fires another turn before the current reply finishes,
 * [streamingJob] is cancelled first; [onCompletion] then drops the
 * half-finished assistant bubble if no tokens ever arrived, so the UI
 * doesn't retain an orphan empty message.
 */
@OptIn(ExperimentalUuidApi::class)
class ChatViewModel(
    private val repository: AiRepository = FakeAiRepository(),
) : ViewModel() {

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private var streamingJob: Job? = null

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        streamingJob?.cancel()

        val userMsg = newMessage(Role.User, trimmed)
        val historyWithUser = _messages.value + userMsg

        val assistantId = Uuid.random().toString()
        val placeholder = Message(
            id = assistantId,
            role = Role.Assistant,
            content = "",
            createdAt = Clock.System.now().toEpochMilliseconds(),
        )

        _messages.value = historyWithUser + placeholder

        streamingJob = viewModelScope.launch {
            repository.sendMessage(historyWithUser)
                .onCompletion { cause ->
                    if (cause != null) {
                        _messages.update { list ->
                            list.filterNot { m -> m.id == assistantId && m.content.isEmpty() }
                        }
                    }
                }
                .collect { delta ->
                    _messages.update { list ->
                        list.map { m ->
                            if (m.id == assistantId) m.copy(content = m.content + delta) else m
                        }
                    }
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
