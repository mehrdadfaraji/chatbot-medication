package com.example.chatbot.medication.ui.add

import com.example.chatbot.medication.domain.validation.ValidationError

/**
 * Every lifecycle state the Add Alarm form can be in.
 *
 *  - [Idle]            — default; user is still typing.
 *  - [Saving]          — validation passed, persistence in flight.
 *                        UI disables the save button.
 *  - [Saved]           — persistence succeeded. The screen observes
 *                        this transition and fires the "pop back to
 *                        home" nav action. Modelled as a state (not
 *                        a one-shot event) so a rotation mid-save
 *                        can't drop the navigation.
 *  - [ValidationError] — the validator found one or more violations;
 *                        the screen surfaces them in a banner. The
 *                        VM stays in this state until the user edits
 *                        any field and hits Save again.
 *  - [Error]           — unrecoverable persistence error. Rare in
 *                        Phase 3 (in-memory repo can't fail) but
 *                        modelled so the screen doesn't need a
 *                        catch-all branch.
 */
sealed interface AddAlarmUiState {
    data object Idle : AddAlarmUiState
    data object Saving : AddAlarmUiState
    data object Saved : AddAlarmUiState
    data class ValidationError(val errors: List<com.example.chatbot.medication.domain.validation.ValidationError>) :
        AddAlarmUiState
    data class Error(val message: String) : AddAlarmUiState
}

// Re-export to avoid ambiguous `ValidationError` imports at call sites.
@Suppress("unused")
private typealias DomainValidationError = ValidationError
