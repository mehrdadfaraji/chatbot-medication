package com.example.chatbot.medication.data.repository

import com.example.chatbot.medication.domain.model.MedicationAlarm
import com.example.chatbot.medication.domain.repository.MedicationAlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

/**
 * Ephemeral, process-lifetime implementation of
 * [MedicationAlarmRepository]. Exists so the UI and AI parser can
 * both be built end-to-end before a database is wired in, and so
 * integration tests can run in-process without file I/O.
 *
 * ### Concurrency
 *
 * Backed by a [MutableStateFlow]. Every read/write goes through the
 * flow's atomic [update] / snapshot semantics — no explicit mutex is
 * needed because the flow itself serialises updates via CAS. Removing
 * the mutex also means the mutators no longer actually suspend,
 * matching the domain-layer comment ("in-memory version doesn't
 * suspend; we keep the keyword for source stability").
 *
 * ### Reactive observation
 *
 * [observeAll] is the flow itself; [observeActiveOnDate] is a [map]
 * over it, so subscribers see a consistent view even as alarms are
 * added / removed concurrently. The Home ViewModel collects
 * [observeActiveOnDate] and re-renders on every emission — that's why
 * saving an alarm from the form automatically refreshes the home
 * timeline without a manual reload hook.
 *
 * ### Defensive copies
 *
 * The flow's value is already an immutable [List], so [getAll] and
 * [getActiveOnDate] can return it directly. Callers can't mutate the
 * backing store by casting the result.
 */
class InMemoryMedicationRepository : MedicationAlarmRepository {

    private val alarms = MutableStateFlow<List<MedicationAlarm>>(emptyList())

    override fun observeAll(): Flow<List<MedicationAlarm>> = alarms.asStateFlow()

    override fun observeActiveOnDate(date: LocalDate): Flow<List<MedicationAlarm>> =
        alarms.map { snapshot ->
            snapshot.filter { it.isActive && date in it.startDate..it.endDate }
        }

    override suspend fun add(alarm: MedicationAlarm) {
        alarms.update { it + alarm }
    }

    override suspend fun delete(id: String) {
        alarms.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun update(alarm: MedicationAlarm) {
        alarms.update { list ->
            list.map { existing -> if (existing.id == alarm.id) alarm else existing }
        }
    }

    override suspend fun getAll(): List<MedicationAlarm> = alarms.value

    override suspend fun getById(id: String): MedicationAlarm? =
        alarms.value.find { it.id == id }

    override suspend fun getActiveOnDate(date: LocalDate): List<MedicationAlarm> =
        alarms.value.filter { it.isActive && date in it.startDate..it.endDate }
}
