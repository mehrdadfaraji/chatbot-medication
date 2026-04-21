package com.example.chatbot.medication.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarm
import com.example.chatbot.medication.domain.repository.MedicationAlarmRepository
import com.example.chatbot.medication.domain.validation.MedicationValidator
import com.example.chatbot.medication.domain.validation.ValidationResult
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
 * Coordinates the Add Alarm form: validate input, persist via the
 * repository, surface success/failure to the screen.
 *
 * ### Why `Saved` is a state, not a one-shot event
 *
 * When the user hits Save, the VM moves `Idle → Saving → Saved`. The
 * screen observes [uiState] and calls its `onSaved` nav action when
 * it sees `Saved`. Using a state (rather than a `SharedFlow<Unit>`)
 * means rotation or a brief composition tear-down mid-save can't
 * "lose" the navigation — the next composition observes the sticky
 * state and acts on it. Correctness-over-purity for a one-shot signal
 * is the right trade-off at this scale.
 *
 * ### Why this VM is per-visit, not app-scoped
 *
 * The nav graph constructs a fresh instance every time the user
 * enters the Add Alarm screen. That way the form's lifecycle state
 * (errors, success flag) resets cleanly between visits without any
 * explicit "reset" call.
 */
class AddAlarmViewModel(
    private val repository: MedicationAlarmRepository,
    private val validator: MedicationValidator = MedicationValidator,
) : ViewModel() {

    private val _uiState = MutableStateFlow<AddAlarmUiState>(AddAlarmUiState.Idle)
    val uiState: StateFlow<AddAlarmUiState> = _uiState.asStateFlow()

    /**
     * Attempt to save the form's current values.
     *
     * Flow:
     *  1. Run [MedicationValidator.validate] synchronously — no I/O
     *     happens on invalid input, so the UI never flashes a Saving
     *     spinner for a broken form.
     *  2. On success, flip to [AddAlarmUiState.Saving], build the
     *     domain model, and delegate to the repository.
     *  3. Emit [AddAlarmUiState.Saved] so the screen's
     *     `LaunchedEffect(uiState)` can nav back home.
     *
     * String fields are [String.trim]-med before persistence so
     * copy-pasted input doesn't carry leading/trailing whitespace
     * into rendered names. Times are [List.sorted] so the stored
     * order matches what the scheduler expects.
     */
    fun save(
        name: String,
        dosage: String,
        frequency: Frequency,
        times: List<LocalTime>,
        startDate: LocalDate,
        endDate: LocalDate,
        notes: String,
    ) {
        val today = todayDate()

        val validation = validator.validate(
            name = name,
            dosage = dosage,
            times = times,
            startDate = startDate,
            endDate = endDate,
            today = today,
        )

        if (validation is ValidationResult.Invalid) {
            _uiState.value = AddAlarmUiState.ValidationError(validation.errors)
            return
        }

        viewModelScope.launch {
            _uiState.value = AddAlarmUiState.Saving
            try {
                val alarm = MedicationAlarm(
                    id = generateUuid(),
                    medicationName = name.trim(),
                    dosage = dosage.trim(),
                    frequency = frequency,
                    times = times.sorted(),
                    startDate = startDate,
                    endDate = endDate,
                    notes = notes.trim(),
                )
                repository.add(alarm)
                _uiState.value = AddAlarmUiState.Saved
            } catch (e: CancellationException) {
                // Let the coroutine cancellation contract through; don't
                // swallow it as a generic error.
                throw e
            } catch (e: Exception) {
                _uiState.value = AddAlarmUiState.Error(
                    message = "Couldn't save. Please try again.",
                )
            }
        }
    }

    /**
     * Dismiss any lingering `ValidationError` / `Error` state and
     * return to `Idle` so the user's next edit isn't fighting a
     * stale banner.
     */
    fun clearError() {
        val current = _uiState.value
        if (current is AddAlarmUiState.ValidationError || current is AddAlarmUiState.Error) {
            _uiState.value = AddAlarmUiState.Idle
        }
    }
}
