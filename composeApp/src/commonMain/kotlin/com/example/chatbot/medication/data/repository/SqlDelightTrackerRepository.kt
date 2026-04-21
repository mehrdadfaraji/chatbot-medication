package com.example.chatbot.medication.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.example.chatbot.medication.db.ActivityEntryEntity
import com.example.chatbot.medication.db.MediAlarmDatabase
import com.example.chatbot.medication.db.PainEntryEntity
import com.example.chatbot.medication.db.SleepEntryEntity
import com.example.chatbot.medication.db.StiffnessEntryEntity
import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.ActivityKind
import com.example.chatbot.medication.domain.model.trackers.MovementAbility
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.PainType
import com.example.chatbot.medication.domain.model.trackers.SleepDuration
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.SleepQuality
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.domain.repository.TrackerRepository
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Persistent implementation of [TrackerRepository] backed by
 * SQLDelight + SQLite.
 *
 * Fourth sibling to [SqlDelightMedicationRepository] and
 * [SqlDelightAppointmentRepository]: same `asFlow().mapToList(Default)`
 * for observation, same `withContext(Default)` for one-shots and
 * mutators, same "suspend on the interface so callers don't change
 * when encoding moves" contract. See those files for the dispatcher
 * rationale (`Default`, not `IO`, because `IO` isn't exposed in
 * common code for our kotlinx-coroutines build and our queries are
 * small enough that Default is fine).
 *
 * ### Encoding choices
 *
 *  * Enums ([PainType], [MovementAbility], [ActivityKind],
 *    [SleepDuration], [SleepQuality]) are stored as their Kotlin
 *    `name`. `valueOf` throws on unknown values — the right outcome
 *    for a hand-corrupted row.
 *  * [Instant] is stored as ISO-8601 UTC (`Instant.toString()` →
 *    `"2026-04-21T14:32:08Z"`). [Instant.parse] round-trips the same
 *    format, zero adapter code.
 *  * The "bucket by local calendar day" filter reads a denormalised
 *    `logDate` column rather than calling `date(loggedAt)` in SQL —
 *    see the `.sq` file comments for why that matters across
 *    timezones.
 *
 * ### Merged feed
 *
 * [observeTrackerEntriesOnDate] combines the four kind-specific
 * flows with [combine]. SQLDelight's `asFlow()` pushes an update the
 * moment *any* table write happens, so adding a pain entry re-emits
 * only the pain flow; the other three keep their last-seen list.
 * [combine] then recomputes the merged list, still newest-first.
 */
@OptIn(ExperimentalTime::class)
class SqlDelightTrackerRepository(
    database: MediAlarmDatabase,
) : TrackerRepository {

    private val painQueries = database.painEntryQueries
    private val stiffnessQueries = database.stiffnessEntryQueries
    private val activityQueries = database.activityEntryQueries
    private val sleepQueries = database.sleepEntryQueries

    // ── Pain ─────────────────────────────────────────────────────────

    override fun observePainOnDate(date: LocalDate): Flow<List<PainEntry>> =
        painQueries.selectPainOnDate(date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun addPain(entry: PainEntry) {
        withContext(Dispatchers.Default) {
            painQueries.insertPain(
                id = entry.id,
                location = entry.location,
                type = entry.type.name,
                intensity = entry.intensity.toLong(),
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
            )
        }
    }

    override suspend fun updatePain(entry: PainEntry) {
        withContext(Dispatchers.Default) {
            painQueries.updatePain(
                location = entry.location,
                type = entry.type.name,
                intensity = entry.intensity.toLong(),
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
                id = entry.id,
            )
        }
    }

    override suspend fun getPainById(id: String): PainEntry? =
        withContext(Dispatchers.Default) {
            painQueries.selectPainById(id).executeAsOneOrNull()?.toDomain()
        }

    // ── Stiffness ────────────────────────────────────────────────────

    override fun observeStiffnessOnDate(date: LocalDate): Flow<List<StiffnessEntry>> =
        stiffnessQueries.selectStiffnessOnDate(date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun addStiffness(entry: StiffnessEntry) {
        withContext(Dispatchers.Default) {
            stiffnessQueries.insertStiffness(
                id = entry.id,
                location = entry.location,
                movementAbility = entry.movementAbility.name,
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
            )
        }
    }

    override suspend fun updateStiffness(entry: StiffnessEntry) {
        withContext(Dispatchers.Default) {
            stiffnessQueries.updateStiffness(
                location = entry.location,
                movementAbility = entry.movementAbility.name,
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
                id = entry.id,
            )
        }
    }

    override suspend fun getStiffnessById(id: String): StiffnessEntry? =
        withContext(Dispatchers.Default) {
            stiffnessQueries.selectStiffnessById(id).executeAsOneOrNull()?.toDomain()
        }

    // ── Activity ─────────────────────────────────────────────────────

    override fun observeActivityOnDate(date: LocalDate): Flow<List<ActivityEntry>> =
        activityQueries.selectActivityOnDate(date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun addActivity(entry: ActivityEntry) {
        withContext(Dispatchers.Default) {
            activityQueries.insertActivity(
                id = entry.id,
                kind = entry.kind.name,
                distanceKm = entry.distanceKm,
                durationMinutes = entry.durationMinutes.toLong(),
                sessions = entry.sessions.toLong(),
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
            )
        }
    }

    override suspend fun updateActivity(entry: ActivityEntry) {
        withContext(Dispatchers.Default) {
            activityQueries.updateActivity(
                kind = entry.kind.name,
                distanceKm = entry.distanceKm,
                durationMinutes = entry.durationMinutes.toLong(),
                sessions = entry.sessions.toLong(),
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
                id = entry.id,
            )
        }
    }

    override suspend fun getActivityById(id: String): ActivityEntry? =
        withContext(Dispatchers.Default) {
            activityQueries.selectActivityById(id).executeAsOneOrNull()?.toDomain()
        }

    // ── Sleep ────────────────────────────────────────────────────────

    override fun observeSleepOnDate(date: LocalDate): Flow<List<SleepEntry>> =
        sleepQueries.selectSleepOnDate(date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun addSleep(entry: SleepEntry) {
        withContext(Dispatchers.Default) {
            sleepQueries.insertSleep(
                id = entry.id,
                duration = entry.duration.name,
                quality = entry.quality.name,
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
            )
        }
    }

    override suspend fun updateSleep(entry: SleepEntry) {
        withContext(Dispatchers.Default) {
            sleepQueries.updateSleep(
                duration = entry.duration.name,
                quality = entry.quality.name,
                notes = entry.notes,
                loggedAt = entry.loggedAt.toString(),
                logDate = entry.loggedAt.localDate().toString(),
                id = entry.id,
            )
        }
    }

    override suspend fun getSleepById(id: String): SleepEntry? =
        withContext(Dispatchers.Default) {
            sleepQueries.selectSleepById(id).executeAsOneOrNull()?.toDomain()
        }

    // ── Merged feed ──────────────────────────────────────────────────

    override fun observeTrackerEntriesOnDate(date: LocalDate): Flow<List<TrackerEntry>> =
        combine(
            observePainOnDate(date),
            observeStiffnessOnDate(date),
            observeActivityOnDate(date),
            observeSleepOnDate(date),
        ) { pains, stiffnesses, activities, sleeps ->
            val merged = ArrayList<TrackerEntry>(
                pains.size + stiffnesses.size + activities.size + sleeps.size,
            )
            pains.forEach { merged += TrackerEntry.Pain(it) }
            stiffnesses.forEach { merged += TrackerEntry.Stiffness(it) }
            activities.forEach { merged += TrackerEntry.Activity(it) }
            sleeps.forEach { merged += TrackerEntry.Sleep(it) }
            merged.sortedByDescending { it.loggedAt }
        }

    // ── Shared delete ────────────────────────────────────────────────

    override suspend fun delete(kind: TrackerKind, id: String) {
        withContext(Dispatchers.Default) {
            when (kind) {
                TrackerKind.PAIN -> painQueries.deletePain(id)
                TrackerKind.STIFFNESS -> stiffnessQueries.deleteStiffness(id)
                TrackerKind.ACTIVITY -> activityQueries.deleteActivity(id)
                TrackerKind.SLEEP -> sleepQueries.deleteSleep(id)
            }
        }
    }
}

// ── Mappers ────────────────────────────────────────────────────────
//
// File-scope so unit tests can exercise the round-trip without
// spinning up a driver. Same pattern as the medication/appointment
// repos.

@OptIn(ExperimentalTime::class)
private fun PainEntryEntity.toDomain(): PainEntry = PainEntry(
    id = id,
    location = location,
    type = PainType.valueOf(type),
    intensity = intensity.toInt(),
    notes = notes,
    loggedAt = Instant.parse(loggedAt),
)

@OptIn(ExperimentalTime::class)
private fun StiffnessEntryEntity.toDomain(): StiffnessEntry = StiffnessEntry(
    id = id,
    location = location,
    movementAbility = MovementAbility.valueOf(movementAbility),
    notes = notes,
    loggedAt = Instant.parse(loggedAt),
)

@OptIn(ExperimentalTime::class)
private fun ActivityEntryEntity.toDomain(): ActivityEntry = ActivityEntry(
    id = id,
    kind = ActivityKind.valueOf(kind),
    distanceKm = distanceKm,
    durationMinutes = durationMinutes.toInt(),
    sessions = sessions.toInt(),
    notes = notes,
    loggedAt = Instant.parse(loggedAt),
)

@OptIn(ExperimentalTime::class)
private fun SleepEntryEntity.toDomain(): SleepEntry = SleepEntry(
    id = id,
    duration = SleepDuration.valueOf(duration),
    quality = SleepQuality.valueOf(quality),
    notes = notes,
    loggedAt = Instant.parse(loggedAt),
)

/**
 * Project an [Instant] into the caller's local calendar date. Used
 * at write time so every row stores the date the user was *actually
 * living in* when they tapped save, not the UTC-rotated date. See
 * the `.sq` file comments for why this is worth a dedicated column.
 */
@OptIn(ExperimentalTime::class)
private fun Instant.localDate(): LocalDate =
    toLocalDateTime(TimeZone.currentSystemDefault()).date
