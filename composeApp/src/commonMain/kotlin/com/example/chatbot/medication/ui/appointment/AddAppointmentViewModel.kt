package com.example.chatbot.medication.ui.appointment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.model.Appointment
import com.example.chatbot.medication.domain.model.AppointmentType
import com.example.chatbot.medication.domain.repository.AppointmentRepository
import com.example.chatbot.medication.domain.validation.AppointmentValidationResult
import com.example.chatbot.medication.domain.validation.AppointmentValidator
import com.example.chatbot.medication.ui.format.generateUuid
import com.example.chatbot.medication.ui.format.todayDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Coordinates the Add Appointment form: validate, persist, surface
 * success/failure. Mirrors [com.example.chatbot.medication.ui.add.AddAlarmViewModel]
 * on every axis (per-visit instance, state-not-event "Saved" signal,
 * [clearError] on any field edit) so both forms behave identically
 * from the user's perspective.
 *
 * ### Save path
 *
 *  1. [AppointmentValidator.validate] runs synchronously — no
 *     persistence happens on invalid input, so the UI never flashes
 *     a Saving spinner for a broken form.
 *  2. On success the VM flips to [AddAppointmentUiState.Saving] and
 *     the repo [AppointmentRepository.add] call runs under
 *     [viewModelScope]. The in-memory repo never actually fails, but
 *     a real persistence layer might, so the catch-all `Error` state
 *     is wired for future use.
 *  3. On success emit [AddAppointmentUiState.Saved]; the screen's
 *     `LaunchedEffect(uiState)` navigates back home.
 */
class AddAppointmentViewModel(
    private val repository: AppointmentRepository,
    private val validator: AppointmentValidator = AppointmentValidator,
) : ViewModel() {

    private val _uiState = MutableStateFlow<AddAppointmentUiState>(AddAppointmentUiState.Idle)
    val uiState: StateFlow<AddAppointmentUiState> = _uiState.asStateFlow()

    fun save(
        type: AppointmentType,
        title: String,
        date: LocalDate,
        time: LocalTime,
        location: String,
        provider: String,
        notes: String,
        reminderMinutesBefore: Int,
    ) {
        val today = todayDate()

        val validation = validator.validate(
            title = title,
            date = date,
            today = today,
            reminderMinutesBefore = reminderMinutesBefore,
        )
        if (validation is AppointmentValidationResult.Invalid) {
            _uiState.value = AddAppointmentUiState.ValidationError(validation.errors)
            return
        }

        viewModelScope.launch {
            _uiState.value = AddAppointmentUiState.Saving
            try {
                val appointment = Appointment(
                    id = generateUuid(),
                    type = type,
                    title = title.trim(),
                    date = date,
                    time = time,
                    location = location.trim(),
                    provider = provider.trim(),
                    notes = notes.trim(),
                    reminderMinutesBefore = reminderMinutesBefore,
                )
                repository.add(appointment)
                _uiState.value = AddAppointmentUiState.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = AddAppointmentUiState.Error(
                    message = "Couldn't save. Please try again.",
                )
            }
        }
    }

    fun clearError() {
        val current = _uiState.value
        if (current is AddAppointmentUiState.ValidationError ||
            current is AddAppointmentUiState.Error
        ) {
            _uiState.value = AddAppointmentUiState.Idle
        }
    }
}
