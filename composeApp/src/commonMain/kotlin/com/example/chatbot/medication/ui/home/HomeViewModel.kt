package com.example.chatbot.medication.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.MedicationScheduler
import com.example.chatbot.medication.domain.model.DoseStatus
import com.example.chatbot.medication.domain.model.MedicationAlarm
import com.example.chatbot.medication.domain.repository.MedicationAlarmRepository
import com.example.chatbot.medication.ui.format.currentTime
import com.example.chatbot.medication.ui.format.formatTime
import com.example.chatbot.medication.ui.format.todayDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

/**
 * Produces [HomeUiState] for the Today screen.
 *
 * ### Data pipeline
 *
 * The VM combines two streams:
 *  1. `repository.observeActiveOnDate(today)` — every alarm whose
 *     course window covers today. Re-emits when the repo mutates
 *     (e.g. the form saves a new alarm), which is what makes the
 *     timeline auto-refresh without a manual pull.
 *  2. [_takenDoseIds] — a local, process-lifetime set of "dose IDs"
 *     the user has tapped to mark taken. A dose ID is
 *     `"<alarm.id>_<time>"` so two alarms firing at the same clock
 *     time are still disambiguated. Kept transient in-memory
 *     deliberately — persisting dose-log history requires a
 *     schema the domain doesn't have yet.
 *
 * Both streams go through [combine] + a single pure transform
 * ([buildUiState]) so the uiState is always consistent with respect
 * to both inputs.
 *
 * ### DoseStatus → TimelineStatus collapse
 *
 * The domain distinguishes five [DoseStatus] variants; the UI only
 * has four [TimelineStatus] variants. The VM bridges them:
 *  - `TAKEN` / `MISSED` / `LATER` map straight through.
 *  - `DUE_NOW` and `UPCOMING` both represent "coming up", but only
 *    the single earliest one is rendered as `NEXT` (the big
 *    highlighted card). Any others collapse to `LATER` so the UI
 *    has exactly one "next" at a time — a deliberate product
 *    decision, not a limitation of the domain model.
 *
 * ### Not here yet
 *
 * No periodic clock tick — if the app sits idle, a dose whose
 * UPCOMING window elapses won't transition to DUE_NOW on its own.
 * The screen refreshes on any repo change or any taken-state tap,
 * which covers the interactive flow. A `ticker` launch is a
 * single-line addition in a later phase if it matters.
 */
class HomeViewModel(
    private val repository: MedicationAlarmRepository,
    private val scheduler: MedicationScheduler = MedicationScheduler,
) : ViewModel() {

    private val _takenDoseIds = MutableStateFlow<Set<String>>(emptySet())

    /**
     * UI state stream. Uses [SharingStarted.WhileSubscribed] with a
     * grace period so a transient composition tear-down (e.g. during
     * back-nav) doesn't cancel the upstream flow and force Home to
     * re-cold-start from `Loading`. Initial value is [HomeUiState.Loading]
     * which flips to the real state on the repo's first emission
     * (effectively instant for the in-memory impl).
     */
    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeActiveOnDate(todayDate()),
        _takenDoseIds,
    ) { alarms, takenIds ->
        buildUiState(
            alarms = alarms,
            today = todayDate(),
            now = currentTime().hourMinuteBucket(),
            takenDoseIds = takenIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = HomeUiState.Loading,
    )

    /**
     * Mark a dose (by [itemId] — the `"<alarm.id>_<time>"` handle the
     * timeline row carries) as taken. Idempotent: re-tapping a taken
     * dose is a no-op because sets de-dupe. The [uiState] combine
     * re-emits on the next frame.
     */
    fun markAsTaken(itemId: String) {
        _takenDoseIds.update { it + itemId }
    }

    // ---------------------------------------------------------------
    // Pure helpers
    // ---------------------------------------------------------------

    private fun buildUiState(
        alarms: List<MedicationAlarm>,
        today: LocalDate,
        now: kotlinx.datetime.LocalTime,
        takenDoseIds: Set<String>,
    ): HomeUiState {
        if (alarms.isEmpty()) return HomeUiState.Empty

        // Step 1: expand alarms × times into draft items, each
        // carrying its raw [DoseStatus] so the next step can decide
        // which ONE of them becomes the "up next" card.
        val drafts = alarms
            .flatMap { alarm ->
                alarm.times.map { time ->
                    val itemId = "${alarm.id}_${time}"
                    val rawStatus = when {
                        itemId in takenDoseIds -> DoseStatus.TAKEN
                        else -> scheduler.doseStatus(
                            alarmTime = time,
                            now = now,
                            today = today,
                            alarm = alarm,
                        )
                    }
                    DraftItem(
                        id = itemId,
                        name = alarm.medicationName,
                        dosage = alarm.dosage,
                        time = time,
                        timeLabel = formatTime(time),
                        dayProgress = buildDayProgress(alarm, today),
                        rawStatus = rawStatus,
                    )
                }
            }
            .sortedBy { it.time }

        // Step 2: pick the single earliest DUE_NOW/UPCOMING to be
        // "NEXT". All others collapse to LATER so the UI only ever
        // has one highlighted card.
        val nextIndex = drafts.indexOfFirst {
            it.rawStatus == DoseStatus.DUE_NOW || it.rawStatus == DoseStatus.UPCOMING
        }

        val timelineItems = drafts.mapIndexed { index, draft ->
            val uiStatus = when (draft.rawStatus) {
                DoseStatus.TAKEN -> TimelineStatus.TAKEN
                DoseStatus.MISSED -> TimelineStatus.MISSED
                DoseStatus.DUE_NOW,
                DoseStatus.UPCOMING,
                -> if (index == nextIndex) TimelineStatus.NEXT else TimelineStatus.LATER
                DoseStatus.LATER -> TimelineStatus.LATER
            }
            TimelineItemUiModel(
                id = draft.id,
                name = draft.name,
                dosage = draft.dosage,
                time = draft.timeLabel,
                dayProgress = draft.dayProgress,
                status = uiStatus,
            )
        }

        val takenCount = timelineItems.count { it.status == TimelineStatus.TAKEN }
        val totalCount = timelineItems.size
        val nextDoseTime = timelineItems.firstOrNull { it.status == TimelineStatus.NEXT }?.time

        return HomeUiState.Success(
            summary = SummaryUiModel(
                takenCount = takenCount,
                totalCount = totalCount,
                nextDoseTime = nextDoseTime,
                remainingCount = totalCount - takenCount,
            ),
            timelineItems = timelineItems,
        )
    }

    private fun buildDayProgress(alarm: MedicationAlarm, today: LocalDate): String {
        val duration = scheduler.courseDuration(alarm.startDate, alarm.endDate)
        if (duration <= 1) return alarm.frequency.label
        val dayNumber = (today.toEpochDays() - alarm.startDate.toEpochDays() + 1).toInt()
        return "Day $dayNumber of $duration"
    }

    /** Internal draft record — the intermediate shape between the
     *  flat map and the NEXT-promotion pass. Never leaves the VM. */
    private data class DraftItem(
        val id: String,
        val name: String,
        val dosage: String,
        val time: kotlinx.datetime.LocalTime,
        val timeLabel: String,
        val dayProgress: String,
        val rawStatus: DoseStatus,
    )
}

/**
 * Strip seconds/nanoseconds from a [kotlinx.datetime.LocalTime].
 *
 * [MedicationScheduler.doseStatus] compares second-of-day with
 * one-hour windows, and we store alarm times at minute resolution.
 * Zeroing sub-minute precision keeps comparisons stable across ticks
 * and makes the VM easier to unit-test with fixed inputs.
 */
private fun kotlinx.datetime.LocalTime.hourMinuteBucket(): kotlinx.datetime.LocalTime =
    kotlinx.datetime.LocalTime(hour, minute)
