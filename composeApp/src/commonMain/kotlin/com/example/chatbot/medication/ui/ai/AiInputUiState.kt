package com.example.chatbot.medication.ui.ai

import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill

/**
 * Snapshot the `AiInputScreen` renders from.
 *
 * The transcript, the in-flight spinner, and the parsed-card state
 * live together in one object because they all move as a unit on a
 * parse round-trip: user types → user bubble + isLoading=true → AI
 * bubble + parsedAlarm (or just AI bubble for rejections) +
 * isLoading=false.
 *
 * Kept as an immutable `data class` with copy-forward updates so the
 * ViewModel never leaks intermediate write states and the
 * `collectAsState` recompositions are stable.
 */
data class AiInputUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val parsedAlarm: MedicationAlarmPrefill? = null,
    val isLoading: Boolean = false,
)
