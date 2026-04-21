package com.example.chatbot.medication.ui.appointment

import com.example.chatbot.medication.domain.validation.AppointmentValidationError

/**
 * Every lifecycle state the Add Appointment form can be in. Mirrors
 * [com.example.chatbot.medication.ui.add.AddAlarmUiState] in shape so
 * both forms can share navigation helpers and testing patterns —
 * only the validation-error payload differs.
 */
sealed interface AddAppointmentUiState {
    data object Idle : AddAppointmentUiState
    data object Saving : AddAppointmentUiState
    data object Saved : AddAppointmentUiState
    data class ValidationError(val errors: List<AppointmentValidationError>) : AddAppointmentUiState
    data class Error(val message: String) : AddAppointmentUiState
}
