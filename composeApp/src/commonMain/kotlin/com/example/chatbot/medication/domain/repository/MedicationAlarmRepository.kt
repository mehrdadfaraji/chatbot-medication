package com.example.chatbot.medication.domain.repository

import com.example.chatbot.medication.domain.model.MedicationAlarm
import kotlinx.datetime.LocalDate

/**
 * Persistence abstraction for [MedicationAlarm] records.
 *
 * Lives in `domain/` — the interface is the contract the rest of the
 * app codes against, while concrete implementations (in-memory today,
 * SQLDelight later) live in `data/`. That split is what lets us swap
 * the storage backend in Phase 3 without touching any ViewModel.
 *
 * ### Why every method is `suspend`
 *
 * The in-memory version doesn't actually suspend — it just reads a
 * list. But we mark every method `suspend` up front so callers
 * (ViewModels) write their code assuming "this can suspend" from day
 * one. When the real persistence arrives and some of these turn into
 * disk or network calls, nothing changes at the call site. Keeping
 * the interface consistent now is a cheap hedge against an
 * inconsistent refactor later.
 *
 * ### Soft-delete semantics
 *
 * [delete] removes the record entirely. If we later want adherence
 * history for deleted alarms, the concrete impl can switch to
 * flipping [MedicationAlarm.isActive] instead — no interface change
 * needed.
 */
interface MedicationAlarmRepository {
    suspend fun add(alarm: MedicationAlarm)
    suspend fun delete(id: String)
    suspend fun update(alarm: MedicationAlarm)
    suspend fun getAll(): List<MedicationAlarm>
    suspend fun getById(id: String): MedicationAlarm?

    /**
     * Every active alarm whose course window covers [date]. Used by
     * the "Today" screen and the notification scheduler to figure out
     * what to fire on a given day.
     */
    suspend fun getActiveOnDate(date: LocalDate): List<MedicationAlarm>
}
