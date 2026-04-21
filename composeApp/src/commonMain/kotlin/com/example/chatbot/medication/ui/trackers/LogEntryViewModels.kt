package com.example.chatbot.medication.ui.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.ActivityKind
import com.example.chatbot.medication.domain.model.trackers.MovementAbility
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.PainType
import com.example.chatbot.medication.domain.model.trackers.SleepDuration
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.SleepQuality
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.domain.repository.TrackerRepository
import com.example.chatbot.medication.ui.format.generateUuid
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Shared lifecycle state for all four `Log*Screen`s.
 *
 * One shape covers both save and delete because both navigate back
 * to the tab on success, and both can error the same way. The tab
 * re-renders from the reactive repo stream, so there's nothing for
 * the screen to do after leaving [Saving] / [Deleting] other than
 * pop back.
 *
 * Parallels [com.example.chatbot.medication.ui.appointment.AddAppointmentUiState]
 * but without a validation-error variant — tracker forms are
 * tolerant by design (blank location is permitted, zero-distance
 * activity is permitted) so the only failure mode is persistence,
 * which maps to [Error].
 */
sealed interface LogEntryUiState {
    data object Idle : LogEntryUiState
    data object Saving : LogEntryUiState
    data object Deleting : LogEntryUiState

    /** Write completed — either add, update, or delete. The screen
     *  listens for this with a `LaunchedEffect(uiState)` and calls
     *  its `onDone` nav callback. */
    data object Done : LogEntryUiState

    data class Error(val message: String) : LogEntryUiState
}

@OptIn(ExperimentalTime::class)
class LogPainViewModel(
    private val repository: TrackerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LogEntryUiState>(LogEntryUiState.Idle)
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    fun submit(
        editingId: String?,
        location: String,
        type: PainType,
        intensity: Int,
        notes: String,
    ) {
        viewModelScope.launch {
            _uiState.value = LogEntryUiState.Saving
            try {
                // Editing preserves the original log timestamp —
                // otherwise tapping "save" on yesterday's entry
                // would shift it to right now. The fetch is cheap
                // (one row by primary key) and keeps loggedAt off
                // the prefill, so AI parses don't have to fabricate
                // one.
                val originalLoggedAt = editingId?.let { repository.getPainById(it)?.loggedAt }
                val entry = PainEntry(
                    id = editingId ?: generateUuid(),
                    location = location.trim(),
                    type = type,
                    intensity = intensity.coerceIn(1, 10),
                    notes = notes.trim(),
                    loggedAt = originalLoggedAt ?: Clock.System.now(),
                )
                if (editingId != null) repository.updatePain(entry)
                else repository.addPain(entry)
                _uiState.value = LogEntryUiState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = LogEntryUiState.Error("Couldn\u2019t save. Please try again.")
            }
        }
    }

    fun delete(id: String) = deleteInternal(_uiState, repository, TrackerKind.PAIN, id, viewModelScope)
}

@OptIn(ExperimentalTime::class)
class LogStiffnessViewModel(
    private val repository: TrackerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LogEntryUiState>(LogEntryUiState.Idle)
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    fun submit(
        editingId: String?,
        location: String,
        movementAbility: MovementAbility,
        notes: String,
    ) {
        viewModelScope.launch {
            _uiState.value = LogEntryUiState.Saving
            try {
                val originalLoggedAt = editingId?.let { repository.getStiffnessById(it)?.loggedAt }
                val entry = StiffnessEntry(
                    id = editingId ?: generateUuid(),
                    location = location.trim(),
                    movementAbility = movementAbility,
                    notes = notes.trim(),
                    loggedAt = originalLoggedAt ?: Clock.System.now(),
                )
                if (editingId != null) repository.updateStiffness(entry)
                else repository.addStiffness(entry)
                _uiState.value = LogEntryUiState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = LogEntryUiState.Error("Couldn\u2019t save. Please try again.")
            }
        }
    }

    fun delete(id: String) = deleteInternal(_uiState, repository, TrackerKind.STIFFNESS, id, viewModelScope)
}

@OptIn(ExperimentalTime::class)
class LogActivityViewModel(
    private val repository: TrackerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LogEntryUiState>(LogEntryUiState.Idle)
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    fun submit(
        editingId: String?,
        kind: ActivityKind,
        distanceKm: Double,
        durationMinutes: Int,
        sessions: Int,
        notes: String,
    ) {
        viewModelScope.launch {
            _uiState.value = LogEntryUiState.Saving
            try {
                val originalLoggedAt = editingId?.let { repository.getActivityById(it)?.loggedAt }
                val entry = ActivityEntry(
                    id = editingId ?: generateUuid(),
                    kind = kind,
                    distanceKm = distanceKm.coerceAtLeast(0.0),
                    durationMinutes = durationMinutes.coerceAtLeast(0),
                    sessions = sessions.coerceAtLeast(1),
                    notes = notes.trim(),
                    loggedAt = originalLoggedAt ?: Clock.System.now(),
                )
                if (editingId != null) repository.updateActivity(entry)
                else repository.addActivity(entry)
                _uiState.value = LogEntryUiState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = LogEntryUiState.Error("Couldn\u2019t save. Please try again.")
            }
        }
    }

    fun delete(id: String) = deleteInternal(_uiState, repository, TrackerKind.ACTIVITY, id, viewModelScope)
}

@OptIn(ExperimentalTime::class)
class LogSleepViewModel(
    private val repository: TrackerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LogEntryUiState>(LogEntryUiState.Idle)
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    fun submit(
        editingId: String?,
        duration: SleepDuration,
        quality: SleepQuality,
        notes: String,
    ) {
        viewModelScope.launch {
            _uiState.value = LogEntryUiState.Saving
            try {
                val originalLoggedAt = editingId?.let { repository.getSleepById(it)?.loggedAt }
                val entry = SleepEntry(
                    id = editingId ?: generateUuid(),
                    duration = duration,
                    quality = quality,
                    notes = notes.trim(),
                    loggedAt = originalLoggedAt ?: Clock.System.now(),
                )
                if (editingId != null) repository.updateSleep(entry)
                else repository.addSleep(entry)
                _uiState.value = LogEntryUiState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = LogEntryUiState.Error("Couldn\u2019t save. Please try again.")
            }
        }
    }

    fun delete(id: String) = deleteInternal(_uiState, repository, TrackerKind.SLEEP, id, viewModelScope)
}

/**
 * Shared delete path for all four kinds. Lives at file-scope so the
 * four VMs stay symmetrical: `delete(id)` on every one turns into
 * the same three-line coroutine. Error copy kept deliberately
 * generic — a failing delete is rare enough that a specific kind-
 * aware message would be noise.
 */
private fun deleteInternal(
    state: MutableStateFlow<LogEntryUiState>,
    repository: TrackerRepository,
    kind: TrackerKind,
    id: String,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    scope.launch {
        state.value = LogEntryUiState.Deleting
        try {
            repository.delete(kind, id)
            state.value = LogEntryUiState.Done
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            state.value = LogEntryUiState.Error("Couldn\u2019t delete. Please try again.")
        }
    }
}
