package com.example.chatbot.medication.ui.home

/**
 * Every visual state the Home screen can render.
 *
 * Sealed + exhaustive: the screen composable's `when` doesn't compile
 * until every state is handled, so adding a future state (e.g. an
 * "all paused" or "sync error" variant) forces a deliberate UI
 * decision instead of silently falling through to the success path.
 *
 *  - [Loading] — initial state before the first repository emission.
 *  - [Empty]   — the user has no active alarms today; the screen
 *                shows a friendly onboarding CTA.
 *  - [Success] — at least one dose to show. The ViewModel has
 *                already flattened alarms × times into
 *                [TimelineItemUiModel]s and summarised them into
 *                [SummaryUiModel].
 *  - [Error]   — unrecoverable error surfacing from the repo layer.
 *                Unused today but reserved so the screen's `when` is
 *                complete once persistence is wired in.
 */
sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState

    data class Success(
        val summary: SummaryUiModel,
        val timelineItems: List<TimelineItemUiModel>,
    ) : HomeUiState

    data class Error(val message: String) : HomeUiState
}
