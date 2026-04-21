package com.example.chatbot.medication.data.repository

import com.example.chatbot.medication.domain.model.MedicationAlarm
import com.example.chatbot.medication.domain.repository.MedicationAlarmRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/**
 * Ephemeral, process-lifetime implementation of
 * [MedicationAlarmRepository]. Exists so the UI and AI parser can
 * both be built end-to-end in Phase 1/2 without a database, and so
 * integration tests can run in-process without file I/O.
 *
 * ### Concurrency
 *
 * Guarded by a [Mutex] because multiple coroutines (the list screen
 * collecting, the form's save button, the notification scheduler's
 * nightly refresh) may touch the repo at once. The mutex makes every
 * mutation + read atomic relative to each other — no half-applied
 * updates, no torn iteration.
 *
 * ### Defensive copies
 *
 * [getAll] and [getActiveOnDate] return a new `List` rather than a
 * view over the internal backing store. That way a caller can't
 * mutate the repo state by casting the returned value back to
 * `MutableList`, and a later refactor that switches the internal
 * storage type won't surprise callers.
 */
class InMemoryMedicationRepository : MedicationAlarmRepository {

    private val mutex = Mutex()
    private val alarms = mutableListOf<MedicationAlarm>()

    override suspend fun add(alarm: MedicationAlarm) = mutex.withLock {
        alarms.add(alarm)
        Unit
    }

    override suspend fun delete(id: String) = mutex.withLock {
        alarms.removeAll { it.id == id }
        Unit
    }

    override suspend fun update(alarm: MedicationAlarm) = mutex.withLock {
        val index = alarms.indexOfFirst { it.id == alarm.id }
        if (index != -1) alarms[index] = alarm
    }

    override suspend fun getAll(): List<MedicationAlarm> = mutex.withLock {
        alarms.toList()
    }

    override suspend fun getById(id: String): MedicationAlarm? = mutex.withLock {
        alarms.find { it.id == id }
    }

    override suspend fun getActiveOnDate(date: LocalDate): List<MedicationAlarm> =
        mutex.withLock {
            alarms.filter { it.isActive && date in it.startDate..it.endDate }
        }
}
