package com.example.chatbot.medication.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.data.remote.MedicationParserRepository
import com.example.chatbot.medication.data.remote.ParseResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the AI-parse conversation: every user turn produces one
 * parser round-trip and one AI turn. When parsing succeeds (with or
 * without a clarification flag) the UI gets a [ParsedAlarmCard]
 * alongside the conversational reply.
 *
 * ### Message flow
 *
 * 1. `init` seeds a single greeting from the assistant.
 * 2. `send(text)`:
 *    - appends a user bubble,
 *    - flips `isLoading = true` and clears any stale parsed card,
 *    - calls the parser,
 *    - branches on [ParseResult]:
 *        * `Success`               → confident confirmation + card
 *        * `SuccessWithClarification` → cautious confirmation + card
 *        * `NotMedication`         → friendly rejection, no card
 *        * `ParseError`/`NetworkError` → apology + error detail
 *    - flips `isLoading = false`.
 *
 * ### Why no cancellation on fresh send
 *
 * A user who sends a second message while the first is in-flight
 * shouldn't silently discard the first reply; instead we let both
 * complete and append in order. Groq responses are fast (< 2s) and
 * the UX of "I typed twice so the AI lost its place" is worse than
 * "I see two replies". If this ever becomes a problem, swap the
 * `launch` for a cancel-and-restart `Job`.
 */
class AiInputViewModel(
    private val parser: MedicationParserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AiInputUiState(
            messages = listOf(
                AiChatMessage(
                    text = "Hi! Tell me about your medication in plain words \u2014 " +
                        "I\u2019ll set up the alarm for you. \uD83D\uDC8A",
                    isUser = false,
                ),
            ),
        ),
    )
    val uiState: StateFlow<AiInputUiState> = _uiState.asStateFlow()

    fun send(userInput: String) {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty()) return

        appendMessage(AiChatMessage(text = trimmed, isUser = true))
        _uiState.update { it.copy(isLoading = true, parsedAlarm = null) }

        viewModelScope.launch {
            when (val result = parser.parse(trimmed)) {
                is ParseResult.Success -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Got it! Here\u2019s what I understood \u2014 " +
                                "does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update { it.copy(isLoading = false, parsedAlarm = result.prefill) }
                }

                is ParseResult.SuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I filled in what I could, but I wasn\u2019t sure " +
                                "about every detail. Please review before saving.",
                            isUser = false,
                        ),
                    )
                    _uiState.update { it.copy(isLoading = false, parsedAlarm = result.prefill) }
                }

                is ParseResult.NotMedication -> {
                    appendMessage(
                        AiChatMessage(
                            text = "That doesn\u2019t look like medication info. Try " +
                                "something like: \u201CAmoxicillin 500mg three times a day " +
                                "for 7 days.\u201D \uD83D\uDC8A",
                            isUser = false,
                        ),
                    )
                    _uiState.update { it.copy(isLoading = false) }
                }

                is ParseResult.ParseError -> {
                    appendMessage(
                        AiChatMessage(text = "Sorry \u2014 ${result.message}", isUser = false),
                    )
                    _uiState.update { it.copy(isLoading = false) }
                }

                is ParseResult.NetworkError -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I couldn\u2019t reach the AI service. Check your " +
                                "connection and try again.",
                            isUser = false,
                        ),
                    )
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    /**
     * Clear the parsed card — used when the user navigates away from
     * the preview and doesn't want it re-appearing on a fresh turn.
     * Messages are kept so the transcript reads like a history.
     */
    fun clearParsed() {
        _uiState.update { it.copy(parsedAlarm = null) }
    }

    private fun appendMessage(message: AiChatMessage) {
        _uiState.update { it.copy(messages = it.messages + message) }
    }
}
