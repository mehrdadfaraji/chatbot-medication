package com.example.chatbot.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.Role
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the chat's message list and handles user input.
 *
 * For now the reply is a local placeholder — later lessons swap this for
 * an [com.example.chatbot.domain.AiRepository] implementation.
 */
@OptIn(ExperimentalUuidApi::class)
class ChatViewModel : ViewModel() {

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        _messages.update { it + newMessage(Role.User, trimmed) }

        viewModelScope.launch {
            delay(PLACEHOLDER_REPLY_DELAY_MS)
            _messages.update { it + newMessage(Role.Assistant, "Echo: $trimmed") }
        }
    }

    private fun newMessage(role: Role, content: String): Message = Message(
        id = Uuid.random().toString(),
        role = role,
        content = content,
        createdAt = Clock.System.now().toEpochMilliseconds(),
    )

    private companion object {
        const val PLACEHOLDER_REPLY_DELAY_MS = 400L
    }
}
