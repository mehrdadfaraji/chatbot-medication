package com.example.chatbot.medication.domain.repository

import com.example.chatbot.medication.domain.model.Appointment
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * Persistence contract for [Appointment] records.
 *
 * Mirrors [MedicationAlarmRepository] in shape on purpose — the Home
 * ViewModel combines both streams, so giving both the same reactive
 * observation surface keeps the merge pure and free of polling.
 *
 * ### Observation vs. one-shot reads
 *
 * [observeAll] / [observeOnDate] return a [Flow] that re-emits on
 * every mutation; the home timeline subscribes to [observeOnDate] and
 * refreshes automatically when the AI parser or the form saves a new
 * appointment. [getAll] / [getById] / [getOnDate] remain for callers
 * (notification scheduler, validators) that only need a one-shot
 * snapshot.
 *
 * Every mutator is `suspend` even though the in-memory impl doesn't
 * actually suspend — consistency with the medication repo means
 * callers write "assumes-suspending" code from day one, and nothing
 * changes at the call site when SQLDelight arrives.
 */
interface AppointmentRepository {

    fun observeAll(): Flow<List<Appointment>>

    /** Live stream of appointments scheduled for [date]. */
    fun observeOnDate(date: LocalDate): Flow<List<Appointment>>

    suspend fun add(appointment: Appointment)
    suspend fun delete(id: String)
    suspend fun update(appointment: Appointment)
    suspend fun getAll(): List<Appointment>
    suspend fun getById(id: String): Appointment?
    suspend fun getOnDate(date: LocalDate): List<Appointment>
}
