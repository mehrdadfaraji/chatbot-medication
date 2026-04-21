package com.example.chatbot.medication.domain.repository

import com.example.chatbot.medication.domain.model.MedicationAlarm
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * Persistence abstraction for [MedicationAlarm] records.
 *
 * Lives in `domain/` — the interface is the contract the rest of the
 * app codes against, while concrete implementations (in-memory today,
 * SQLDelight later) live in `data/`. That split is what lets us swap
 * the storage backend in a later phase without touching any ViewModel.
 *
 * ### Observation vs. one-shot reads
 *
 * [observeAll] / [observeActiveOnDate] return a [Flow] that re-emits
 * on every mutation. The Home ViewModel subscribes to
 * [observeActiveOnDate] in `init`, which means adding an alarm from
 * the form automatically re-renders the home timeline — no manual
 * refresh hook, no `LaunchedEffect` on back-nav. [getAll] / [getById]
 * remain for callers (notification scheduler, validators) that need a
 * one-shot snapshot without a subscription.
 *
 * ### Why every mutator is `suspend`
 *
 * The in-memory version doesn't actually suspend — it just updates a
 * state flow. But we mark every mutator `suspend` up front so callers
 * (ViewModels) write their code assuming "this can suspend" from day
 * one. When the real persistence arrives and these turn into disk or
 * network calls, nothing changes at the call site.
 *
 * ### Soft-delete semantics
 *
 * [delete] removes the record entirely. If we later want adherence
 * history for deleted alarms, the concrete impl can switch to
 * flipping [MedicationAlarm.isActive] instead — no interface change
 * needed.
 */
interface MedicationAlarmRepository {

    /** Live stream of every alarm currently in the store. */
    fun observeAll(): Flow<List<MedicationAlarm>>

    /**
     * Live stream of active alarms whose course window covers [date].
     * Used by the "Today" screen and the notification scheduler to
     * figure out what to fire on a given day.
     */
    fun observeActiveOnDate(date: LocalDate): Flow<List<MedicationAlarm>>

    suspend fun add(alarm: MedicationAlarm)
    suspend fun delete(id: String)
    suspend fun update(alarm: MedicationAlarm)
    suspend fun getAll(): List<MedicationAlarm>
    suspend fun getById(id: String): MedicationAlarm?

    /** One-shot version of [observeActiveOnDate] — a snapshot of
     *  active alarms covering [date] at the moment of the call. */
    suspend fun getActiveOnDate(date: LocalDate): List<MedicationAlarm>
}
