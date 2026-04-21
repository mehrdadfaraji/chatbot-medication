package com.example.chatbot.medication.domain.repository

import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * Persistence contract for the four tracker entry types.
 *
 * Modeled as one repository (not four) because:
 *  - SQLDelight databases can't fan out across classes cleanly —
 *    every `MediAlarmDatabase.*Queries` lives on the same opened
 *    database, so the concrete impl is naturally one class anyway,
 *  - the Tracker tab needs a **merged** today-feed, which is much
 *    easier to build when the four streams come from one object
 *    (see [observeTrackerEntriesOnDate]),
 *  - call sites don't multiply: every screen (TrackerTab + the four
 *    Log forms) holds exactly one `TrackerRepository` and branches
 *    internally.
 *
 * ### Observation vs. one-shot reads
 *
 * Every kind exposes `observeOnDate(date)` — the Tracker tab
 * subscribes via [observeTrackerEntriesOnDate], which internally
 * combines the four flows so the feed updates reactively when any
 * kind's data changes. Suspend `getById` methods exist for edit
 * flows where the log screen needs a snapshot at load time but not
 * a subscription.
 *
 * ### Why every mutator is `suspend`
 *
 * Same rationale as [MedicationAlarmRepository] /
 * [AppointmentRepository]: the interface lets callers write
 * "assumes-suspending" code from day one, and the SQLDelight impl
 * actually needs the dispatcher hop for SQLite's blocking API.
 */
interface TrackerRepository {

    // ── Pain ─────────────────────────────────────────────────────────

    fun observePainOnDate(date: LocalDate): Flow<List<PainEntry>>

    suspend fun addPain(entry: PainEntry)
    suspend fun updatePain(entry: PainEntry)
    suspend fun getPainById(id: String): PainEntry?

    // ── Stiffness ────────────────────────────────────────────────────

    fun observeStiffnessOnDate(date: LocalDate): Flow<List<StiffnessEntry>>

    suspend fun addStiffness(entry: StiffnessEntry)
    suspend fun updateStiffness(entry: StiffnessEntry)
    suspend fun getStiffnessById(id: String): StiffnessEntry?

    // ── Activity ─────────────────────────────────────────────────────

    fun observeActivityOnDate(date: LocalDate): Flow<List<ActivityEntry>>

    suspend fun addActivity(entry: ActivityEntry)
    suspend fun updateActivity(entry: ActivityEntry)
    suspend fun getActivityById(id: String): ActivityEntry?

    // ── Sleep ────────────────────────────────────────────────────────

    fun observeSleepOnDate(date: LocalDate): Flow<List<SleepEntry>>

    suspend fun addSleep(entry: SleepEntry)
    suspend fun updateSleep(entry: SleepEntry)
    suspend fun getSleepById(id: String): SleepEntry?

    // ── Merged feed ──────────────────────────────────────────────────

    /**
     * Unified stream of every tracker entry logged on [date], wrapped
     * in the sealed [TrackerEntry] so the caller can render a single
     * feed with one `when` branch per variant. The concrete impl
     * combines the four kind-specific flows internally, so the merge
     * is reactive: adding a pain entry refreshes the feed without
     * affecting sleep / activity / stiffness subscriptions.
     */
    fun observeTrackerEntriesOnDate(date: LocalDate): Flow<List<TrackerEntry>>

    // ── Shared delete ────────────────────────────────────────────────

    /**
     * Polymorphic delete. Takes a [TrackerKind] + `id` because
     * SQLDelight's PK columns live on four different tables and the
     * caller often has only the kind + id on hand (e.g. the log
     * list's "Delete" button). The impl dispatches to the matching
     * table's `deleteById`.
     */
    suspend fun delete(kind: TrackerKind, id: String)
}
