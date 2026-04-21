package com.example.chatbot.medication.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.data.remote.HealthParserRepository
import com.example.chatbot.medication.data.remote.ParseResult
import com.example.chatbot.medication.domain.repository.TrackerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the AI-parse conversation: every user turn produces one
 * parser round-trip and one AI turn. When parsing succeeds the UI
 * gets a medication / appointment preview card or a tracker log
 * card alongside the conversational reply.
 *
 * ### Message flow
 *
 * 1. `init` seeds a single greeting from the assistant.
 * 2. `send(text)`:
 *    - appends a user bubble,
 *    - flips `isLoading = true` and clears any stale parsed card,
 *    - calls the parser,
 *    - branches on [ParseResult]:
 *        * `MedicationSuccess[…]`   → confident/cautious message +
 *          green medication card (routes to Add Alarm form on Save)
 *        * `AppointmentSuccess[…]`  → confident/cautious message +
 *          blue appointment card (routes to Add Appointment form)
 *        * `PainSuccess[…]` / `StiffnessSuccess[…]` /
 *          `ActivitySuccess[…]` / `SleepSuccess[…]` → tracker card
 *          with Save/Discard; Save writes straight to the repo via
 *          [saveTracker], no form round-trip.
 *        * `NotHealthRelated`       → friendly rejection, no card
 *        * `ParseError`/`NetworkError` → apology + error detail
 *    - flips `isLoading = false`.
 *
 * ### Why the TrackerRepository is owned here
 *
 * Reminders route back into their form screens because the user
 * typically wants to review/adjust a schedule before it's armed.
 * Trackers are point-in-time logs — there's no scheduling layer to
 * review, so forcing a four-screen round-trip (AI → card → edit
 * form → save) for one-shot entries would be gratuitous. Instead
 * the VM owns the `TrackerRepository` so Save is a one-liner from
 * the card without leaking a coroutine scope into the NavGraph.
 *
 * ### Why no cancellation on fresh send
 *
 * A user who sends a second message while the first is in-flight
 * shouldn't silently discard the first reply; instead we let both
 * complete and append in order. Groq responses are fast (< 2s) and
 * "I typed twice so the AI lost its place" is a worse UX than "I
 * see two replies". If this ever becomes a problem, swap the
 * `launch` for a cancel-and-restart `Job`.
 */
class AiInputViewModel(
    private val parser: HealthParserRepository,
    private val trackerRepository: TrackerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AiInputUiState(
            messages = listOf(
                AiChatMessage(
                    text = "Hi! Tell me about a medication, an appointment, or a " +
                        "pain / stiffness / activity / sleep log \u2014 I\u2019ll set " +
                        "it up for you. \uD83D\uDC8A",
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
        _uiState.update { it.copy(isLoading = true, parsedResult = null) }

        viewModelScope.launch {
            when (val result = parser.parse(trimmed)) {
                is ParseResult.MedicationSuccess -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Got it! Here\u2019s the medication I understood \u2014 " +
                                "does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Medication(result.prefill),
                        )
                    }
                }

                is ParseResult.MedicationSuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I filled in the medication details, but I wasn\u2019t " +
                                "sure about every field. Please review before saving.",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Medication(result.prefill),
                        )
                    }
                }

                is ParseResult.AppointmentSuccess -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Got it! Here\u2019s the appointment I understood \u2014 " +
                                "does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Appointment(result.prefill),
                        )
                    }
                }

                is ParseResult.AppointmentSuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I drafted the appointment, but a couple of details " +
                                "were guesses. Please double-check before saving.",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Appointment(result.prefill),
                        )
                    }
                }

                is ParseResult.PainSuccess -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Pain logged. Does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Pain(result.entry),
                        )
                    }
                }

                is ParseResult.PainSuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I logged your pain \u2014 but wasn\u2019t sure about " +
                                "some details. Please review before saving.",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Pain(result.entry),
                        )
                    }
                }

                is ParseResult.StiffnessSuccess -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Stiffness logged. Does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Stiffness(result.entry),
                        )
                    }
                }

                is ParseResult.StiffnessSuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I logged the stiffness \u2014 but wasn\u2019t sure " +
                                "about some details. Please review.",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Stiffness(result.entry),
                        )
                    }
                }

                is ParseResult.ActivitySuccess -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Activity logged. Does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Activity(result.entry),
                        )
                    }
                }

                is ParseResult.ActivitySuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I logged the activity \u2014 but was missing a " +
                                "detail or two. Please review before saving.",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Activity(result.entry),
                        )
                    }
                }

                is ParseResult.SleepSuccess -> {
                    appendMessage(
                        AiChatMessage(
                            text = "Sleep logged. Does this look right?",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Sleep(result.entry),
                        )
                    }
                }

                is ParseResult.SleepSuccessWithClarification -> {
                    appendMessage(
                        AiChatMessage(
                            text = "I logged your sleep \u2014 but guessed on the " +
                                "duration or quality. Please review.",
                            isUser = false,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            parsedResult = ParsedResult.Sleep(result.entry),
                        )
                    }
                }

                is ParseResult.NotHealthRelated -> {
                    appendMessage(
                        AiChatMessage(
                            text = "That doesn\u2019t look like a medication, appointment, " +
                                "or a pain / stiffness / activity / sleep log. Try " +
                                "something like \u201CAmoxicillin 500mg three times a " +
                                "day,\u201D \u201CDentist Friday at 2:30pm,\u201D or " +
                                "\u201CRan 5km in 28 minutes.\u201D",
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
     * Persist a tracker entry the user just confirmed on a parsed
     * card. Non-tracker variants are a no-op so the call site can
     * pass any [ParsedResult] without pattern-matching; the UI only
     * wires this onto tracker cards anyway.
     *
     * The parsed card is cleared on the same tick so the user
     * doesn't see the same card still sitting there after Save —
     * the transcript keeps the "logged" confirmation bubble as
     * history, which is what the user wants.
     */
    fun saveTracker(result: ParsedResult) {
        viewModelScope.launch {
            when (result) {
                is ParsedResult.Pain -> trackerRepository.addPain(result.entry)
                is ParsedResult.Stiffness -> trackerRepository.addStiffness(result.entry)
                is ParsedResult.Activity -> trackerRepository.addActivity(result.entry)
                is ParsedResult.Sleep -> trackerRepository.addSleep(result.entry)
                is ParsedResult.Medication,
                is ParsedResult.Appointment -> Unit
            }
        }
        _uiState.update { it.copy(parsedResult = null) }
        appendMessage(
            AiChatMessage(
                text = "Saved. \u2705 Anything else to log?",
                isUser = false,
            ),
        )
    }

    /**
     * Clear the parsed card — used when the user discards the
     * parsed result or navigates away. Messages are kept so the
     * transcript reads like a history.
     */
    fun clearParsed() {
        _uiState.update { it.copy(parsedResult = null) }
    }

    private fun appendMessage(message: AiChatMessage) {
        _uiState.update { it.copy(messages = it.messages + message) }
    }
}
