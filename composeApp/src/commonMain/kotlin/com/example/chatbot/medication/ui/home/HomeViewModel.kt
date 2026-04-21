package com.example.chatbot.medication.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.MedicationScheduler
import com.example.chatbot.medication.domain.model.Appointment
import com.example.chatbot.medication.domain.model.DoseStatus
import com.example.chatbot.medication.domain.model.MedicationAlarm
import com.example.chatbot.medication.domain.repository.AppointmentRepository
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
import kotlinx.datetime.LocalTime

/**
 * Produces [HomeUiState] for the Today screen.
 *
 * ### Data pipeline
 *
 * The VM combines three streams:
 *  1. `medicationRepository.observeActiveOnDate(today)` — every alarm
 *     whose course window covers today. Re-emits when the repo
 *     mutates, which is what makes the timeline auto-refresh after
 *     the form saves.
 *  2. `appointmentRepository.observeOnDate(today)` — every
 *     appointment scheduled for today. Same reactive contract.
 *  3. [_takenDoseIds] — a local, process-lifetime set of dose IDs
 *     the user has tapped to mark taken. Kept transient in-memory
 *     deliberately — persistent dose-log history needs a schema the
 *     domain doesn't have yet.
 *
 * All three go through [combine] + a single pure transform
 * ([buildUiState]) so the uiState is always consistent w.r.t every
 * input.
 *
 * ### Status collapse
 *
 *  - Medication: domain [DoseStatus] has five variants; UI
 *    [ScheduleStatus] has four. `TAKEN` maps to `DONE`, `MISSED`
 *    maps straight through, `LATER` maps straight through, and
 *    `DUE_NOW` / `UPCOMING` both represent "coming up" — only the
 *    single earliest one becomes `NEXT`, the rest fall back to
 *    `LATER`. One highlighted card at a time, by design.
 *  - Appointment: three states — `DONE` (time passed), `NEXT`
 *    (within the next 60 minutes), `LATER` (else). Appointments
 *    never become `MISSED`: the domain has no "acknowledge" action
 *    for them yet, so past-time is just past-time.
 *
 *  The single-NEXT rule runs across the *merged* timeline: if a
 *  medication dose and an appointment are both "coming up", whichever
 *  is earlier by clock time becomes `NEXT` and the other degrades.
 *
 * ### Not here yet
 *
 * No periodic clock tick — if the app sits idle across a "LATER →
 * NEXT" boundary, the UI won't auto-transition. Any repo change or
 * any taken-state tap re-runs the pipeline, which covers the
 * interactive flow. A `ticker` launch is a single-line addition in a
 * later phase.
 */
class HomeViewModel(
    private val medicationRepository: MedicationAlarmRepository,
    private val appointmentRepository: AppointmentRepository,
    private val scheduler: MedicationScheduler = MedicationScheduler,
) : ViewModel() {

    private val _takenDoseIds = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<HomeUiState> = combine(
        medicationRepository.observeActiveOnDate(todayDate()),
        appointmentRepository.observeOnDate(todayDate()),
        _takenDoseIds,
    ) { alarms, appointments, takenIds ->
        buildUiState(
            alarms = alarms,
            appointments = appointments,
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
     * dose is a no-op because sets de-dupe.
     */
    fun markAsTaken(itemId: String) {
        _takenDoseIds.update { it + itemId }
    }

    // ---------------------------------------------------------------
    // Pure helpers
    // ---------------------------------------------------------------

    private fun buildUiState(
        alarms: List<MedicationAlarm>,
        appointments: List<Appointment>,
        today: LocalDate,
        now: LocalTime,
        takenDoseIds: Set<String>,
    ): HomeUiState {
        if (alarms.isEmpty() && appointments.isEmpty()) return HomeUiState.Empty

        // Step 1a: expand alarms × times into medication drafts.
        val medDrafts = alarms.flatMap { alarm ->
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
                MedicationDraft(
                    id = itemId,
                    name = alarm.medicationName,
                    dosage = alarm.dosage,
                    time = time,
                    sortKey = time.toSecondOfDay(),
                    timeLabel = formatTime(time),
                    dayProgress = buildDayProgress(alarm, today),
                    rawStatus = rawStatus,
                )
            }
        }

        // Step 1b: appointments become drafts too. Status is derived
        // purely from clock position: [-∞..0min) done, [0..60min) next,
        // [60min..+∞) later.
        val apptDrafts = appointments.map { appt ->
            val minutesFromNow = (appt.time.toSecondOfDay() - now.toSecondOfDay()) / 60
            val status = when {
                minutesFromNow < 0 -> ScheduleStatus.DONE
                minutesFromNow < 60 -> ScheduleStatus.NEXT
                else -> ScheduleStatus.LATER
            }
            AppointmentDraft(
                id = appt.id,
                title = appt.title,
                type = appt.type,
                location = appt.location,
                provider = appt.provider,
                time = appt.time,
                sortKey = appt.time.toSecondOfDay(),
                timeLabel = formatTime(appt.time),
                status = status,
            )
        }

        // Step 2: pick the single earliest "coming up" item across
        // BOTH lists and promote it to NEXT. Tied sort-keys favour
        // medication only because stable sort keeps insertion order.
        data class Ranked(val sortKey: Int, val isMedUpcoming: Boolean, val isApptNext: Boolean)

        val ranked = buildList {
            medDrafts.forEach {
                add(
                    Ranked(
                        sortKey = it.sortKey,
                        isMedUpcoming = it.rawStatus == DoseStatus.DUE_NOW ||
                            it.rawStatus == DoseStatus.UPCOMING,
                        isApptNext = false,
                    ),
                )
            }
            apptDrafts.forEach {
                add(
                    Ranked(
                        sortKey = it.sortKey,
                        isMedUpcoming = false,
                        isApptNext = it.status == ScheduleStatus.NEXT,
                    ),
                )
            }
        }
        val nextSortKey = ranked
            .filter { it.isMedUpcoming || it.isApptNext }
            .minOfOrNull { it.sortKey }

        // Step 3: project drafts onto the sealed UI type, applying
        // the NEXT promotion / degrade rule.
        val medItems: List<ScheduleItem> = medDrafts.map { draft ->
            val uiStatus = when (draft.rawStatus) {
                DoseStatus.TAKEN -> ScheduleStatus.DONE
                DoseStatus.MISSED -> ScheduleStatus.MISSED
                DoseStatus.DUE_NOW,
                DoseStatus.UPCOMING,
                -> if (draft.sortKey == nextSortKey) ScheduleStatus.NEXT else ScheduleStatus.LATER
                DoseStatus.LATER -> ScheduleStatus.LATER
            }
            ScheduleItem.MedicationItem(
                id = draft.id,
                time = draft.timeLabel,
                status = uiStatus,
                sortKey = draft.sortKey,
                name = draft.name,
                dosage = draft.dosage,
                dayProgress = draft.dayProgress,
            )
        }
        val apptItems: List<ScheduleItem> = apptDrafts.map { draft ->
            val uiStatus = when (draft.status) {
                ScheduleStatus.NEXT ->
                    if (draft.sortKey == nextSortKey) ScheduleStatus.NEXT else ScheduleStatus.LATER
                else -> draft.status
            }
            ScheduleItem.AppointmentItem(
                id = draft.id,
                time = draft.timeLabel,
                status = uiStatus,
                sortKey = draft.sortKey,
                title = draft.title,
                type = draft.type,
                location = draft.location,
                provider = draft.provider,
            )
        }

        val allItems = (medItems + apptItems).sortedBy { it.sortKey }

        // Summary counts medication doses only — see [SummaryUiModel]
        // doc for why appointments aren't rolled in.
        val takenCount = medItems.count { it.status == ScheduleStatus.DONE }
        val totalCount = medItems.size
        val nextDoseTime = medItems
            .firstOrNull { it.status == ScheduleStatus.NEXT }
            ?.time

        return HomeUiState.Success(
            summary = SummaryUiModel(
                takenCount = takenCount,
                totalCount = totalCount,
                nextDoseTime = nextDoseTime,
                remainingCount = totalCount - takenCount,
                appointmentCount = apptItems.size,
            ),
            scheduleItems = allItems,
        )
    }

    private fun buildDayProgress(alarm: MedicationAlarm, today: LocalDate): String {
        val duration = scheduler.courseDuration(alarm.startDate, alarm.endDate)
        if (duration <= 1) return alarm.frequency.label
        val dayNumber = (today.toEpochDays() - alarm.startDate.toEpochDays() + 1).toInt()
        return "Day $dayNumber of $duration"
    }

    /** Intermediate medication shape — between the flat-map and the
     *  NEXT-promotion pass. Never leaves the VM. */
    private data class MedicationDraft(
        val id: String,
        val name: String,
        val dosage: String,
        val time: LocalTime,
        val sortKey: Int,
        val timeLabel: String,
        val dayProgress: String,
        val rawStatus: DoseStatus,
    )

    /** Intermediate appointment shape — likewise VM-only. */
    private data class AppointmentDraft(
        val id: String,
        val title: String,
        val type: com.example.chatbot.medication.domain.model.AppointmentType,
        val location: String,
        val provider: String,
        val time: LocalTime,
        val sortKey: Int,
        val timeLabel: String,
        val status: ScheduleStatus,
    )
}

/**
 * Strip seconds/nanoseconds from a [LocalTime].
 *
 * [MedicationScheduler.doseStatus] compares second-of-day with
 * one-hour windows, and we store alarm times at minute resolution.
 * Zeroing sub-minute precision keeps comparisons stable across ticks
 * and makes the VM easier to unit-test with fixed inputs.
 */
private fun LocalTime.hourMinuteBucket(): LocalTime =
    LocalTime(hour, minute)
