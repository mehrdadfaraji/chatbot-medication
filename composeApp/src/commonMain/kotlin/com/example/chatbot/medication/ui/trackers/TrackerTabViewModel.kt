package com.example.chatbot.medication.ui.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.model.trackers.TrackerEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.domain.repository.TrackerRepository
import com.example.chatbot.medication.ui.format.todayDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Produces [TrackerTabUiState] for the Trackers tab.
 *
 * Thin wrapper around [TrackerRepository.observeTrackerEntriesOnDate]:
 * we map the already-merged, already-sorted flow into a UI state that
 * also carries a per-kind count for the grid badges. No
 * manual reload — SQLDelight re-emits the stream whenever any tracker
 * table changes, so adding or editing a log on a child screen updates
 * the tab the moment the user pops back.
 *
 * ### Delete
 *
 * [deleteEntry] is exposed here (instead of asking the log row
 * composable to carry a repository) so the row composable stays a
 * pure display. The tab screen wires a confirmation step; this VM
 * just fires the repo call in [viewModelScope].
 */
class TrackerTabViewModel(
    private val repository: TrackerRepository,
) : ViewModel() {

    val uiState: StateFlow<TrackerTabUiState> = repository
        .observeTrackerEntriesOnDate(todayDate())
        .map { entries -> buildUiState(entries) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = TrackerTabUiState.Loading,
        )

    fun deleteEntry(kind: TrackerKind, id: String) {
        viewModelScope.launch {
            repository.delete(kind, id)
        }
    }

    private fun buildUiState(entries: List<TrackerEntry>): TrackerTabUiState {
        val counts = TrackerCounts(
            pain = entries.count { it is TrackerEntry.Pain },
            stiffness = entries.count { it is TrackerEntry.Stiffness },
            activity = entries.count { it is TrackerEntry.Activity },
            sleep = entries.count { it is TrackerEntry.Sleep },
        )
        return TrackerTabUiState.Loaded(entries = entries, counts = counts)
    }
}

/**
 * Two states: `Loading` is shown only for the blink between the
 * `stateIn` initial value and the first flow emission — by design
 * no `Error` state because the repo's `observe*` can't fail without
 * the whole database being gone, in which case the rest of the app
 * is also unreachable. Empty grids are *not* an error — they're a
 * [Loaded] with empty `entries`.
 */
sealed interface TrackerTabUiState {
    data object Loading : TrackerTabUiState
    data class Loaded(
        val entries: List<TrackerEntry>,
        val counts: TrackerCounts,
    ) : TrackerTabUiState
}
