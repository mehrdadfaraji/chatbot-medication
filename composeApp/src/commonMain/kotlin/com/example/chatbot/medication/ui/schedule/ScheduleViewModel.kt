package com.example.chatbot.medication.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.medication.domain.model.Appointment
import com.example.chatbot.medication.domain.repository.AppointmentRepository
import com.example.chatbot.medication.ui.format.currentTime
import com.example.chatbot.medication.ui.format.formatDate
import com.example.chatbot.medication.ui.format.formatRelativeDate
import com.example.chatbot.medication.ui.format.formatTime
import com.example.chatbot.medication.ui.format.shortDayName
import com.example.chatbot.medication.ui.format.todayDate
import com.example.chatbot.medication.ui.home.ScheduleItem
import com.example.chatbot.medication.ui.home.ScheduleStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Produces [ScheduleUiState] for the Schedule tab.
 *
 * Observes every appointment in the repo (not just today's), buckets
 * them by date, and derives a [ScheduleStatus] from the clock:
 *
 *  - past date → `DONE` (visit already happened)
 *  - today + time already passed → `DONE`
 *  - today + within the next 60 minutes → `NEXT`
 *  - today + further out → `LATER`
 *  - future date → `LATER`
 *
 * `NEXT` promotion runs *only* for today so the Schedule list
 * doesn't highlight "an appointment three days from now" as
 * attention-grabbing. The Home timeline already owns the
 * single-NEXT-across-types contract; this view is a calendar
 * overview, not a next-action prompt.
 *
 * Medications are intentionally excluded from v1 of this view —
 * see [ScheduleUiState] docs for the rationale.
 */
class ScheduleViewModel(
    private val appointmentRepository: AppointmentRepository,
) : ViewModel() {

    val uiState: StateFlow<ScheduleUiState> = appointmentRepository.observeAll()
        .map { appointments ->
            if (appointments.isEmpty()) {
                ScheduleUiState.Empty
            } else {
                ScheduleUiState.Success(
                    groups = buildGroups(
                        appointments = appointments,
                        today = todayDate(),
                        now = currentTime(),
                    ),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ScheduleUiState.Loading,
        )

    private fun buildGroups(
        appointments: List<Appointment>,
        today: LocalDate,
        now: LocalTime,
    ): List<ScheduleGroup> = appointments
        .sortedWith(compareBy({ it.date }, { it.time }))
        .groupBy { it.date }
        .map { (date, items) ->
            ScheduleGroup(
                date = date,
                headerLabel = formatRelativeDate(date, today),
                secondaryLabel = secondaryLabelFor(date, today),
                items = items.map { toScheduleItem(it, today, now) },
            )
        }

    private fun toScheduleItem(
        appointment: Appointment,
        today: LocalDate,
        now: LocalTime,
    ): ScheduleItem.AppointmentItem {
        val status = when {
            appointment.date < today -> ScheduleStatus.DONE
            appointment.date > today -> ScheduleStatus.LATER
            else -> {
                // same date as today → decide by clock position
                val minutesFromNow =
                    (appointment.time.toSecondOfDay() - now.toSecondOfDay()) / 60
                when {
                    minutesFromNow < 0 -> ScheduleStatus.DONE
                    minutesFromNow < 60 -> ScheduleStatus.NEXT
                    else -> ScheduleStatus.LATER
                }
            }
        }
        return ScheduleItem.AppointmentItem(
            id = appointment.id,
            time = formatTime(appointment.time),
            status = status,
            sortKey = appointment.time.toSecondOfDay(),
            title = appointment.title,
            type = appointment.type,
            location = appointment.location,
            provider = appointment.provider,
        )
    }

    /**
     * For the relative-labelled buckets (Today / Tomorrow /
     * Yesterday) the primary line isn't self-explanatory, so we
     * tuck the actual date underneath. For absolute-labelled
     * buckets we return `null` — "Thu, Apr 23 / Thu, Apr 23" would
     * just look broken.
     */
    private fun secondaryLabelFor(date: LocalDate, today: LocalDate): String? {
        val delta = (date.toEpochDays() - today.toEpochDays()).toInt()
        return when (delta) {
            0, 1, -1 -> "${shortDayName(date.dayOfWeek)}, ${formatDate(date)}"
            else -> null
        }
    }
}
