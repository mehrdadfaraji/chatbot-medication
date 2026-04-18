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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * the repository's Flow<String> and append each delta onto that
 * placeholder's content. This drives a live, growing bubble in the UI
 * without any new state type.
 */
@OptIn(ExperimentalUuidApi::class)
class ChatViewModel(
    private val repository: AiRepository = FakeAiRepository(),
) : ViewModel() {

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val historyWithUser = _messages.value + newMessage(Role.User, trimmed)
        _messages.value = historyWithUser

        val assistantId = Uuid.random().toString()
        _messages.update {
            it + Message(
                id = assistantId,
                role = Role.Assistant,
                content = "",
                createdAt = Clock.System.now().toEpochMilliseconds(),
            )
        }

        viewModelScope.launch {
            repository.sendMessage(historyWithUser).collect { delta ->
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
