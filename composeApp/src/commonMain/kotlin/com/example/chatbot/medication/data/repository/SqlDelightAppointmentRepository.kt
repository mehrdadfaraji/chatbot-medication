package com.example.chatbot.medication.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.example.chatbot.medication.db.AppointmentEntity
import com.example.chatbot.medication.db.MediAlarmDatabase
import com.example.chatbot.medication.domain.model.Appointment
import com.example.chatbot.medication.domain.model.AppointmentType
import com.example.chatbot.medication.domain.repository.AppointmentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Persistent implementation of [AppointmentRepository] backed by
 * SQLDelight + SQLite.
 *
 * Structural twin of [SqlDelightMedicationRepository] — same
 * `asFlow().mapToList(Dispatchers.Default)` pattern for reactive
 * observation, same `withContext(Default)` wrapping for mutators
 * and one-shot reads. The two repositories stay in shape lockstep
 * because the Home VM merges their flows and the merge is only as
 * well-behaved as the less-consistent side. See the medication
 * repo for the "why Default, not IO" note.
 *
 * ### Encoding choices
 *
 *  * `type` — the [AppointmentType] enum is stored as its Kotlin
 *    `name` ("DENTIST", "LAB_TEST", …). The enum is the parser's
 *    closed vocabulary, so `valueOf` is safe by construction; if the
 *    app ever sees an unknown row (e.g. after a manual SQLite edit)
 *    [AppointmentType.valueOf] throws and the caller treats that as
 *    corrupt data, which is the right outcome.
 *  * `time` — encoded as `"HH:MM"` (24-hour). Same string-sort-is-
 *    chronological trick we use for dates.
 *  * `reminderMinutesBefore` — stored as SQLite INTEGER (Long on the
 *    Kotlin side) and narrowed to `Int` here; 1440 (one day) fits
 *    comfortably and is the largest value the prompt emits today.
 */
class SqlDelightAppointmentRepository(
    database: MediAlarmDatabase,
) : AppointmentRepository {

    private val queries = database.appointmentQueries

    override fun observeAll(): Flow<List<Appointment>> =
        queries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeOnDate(date: LocalDate): Flow<List<Appointment>> =
        queries.selectOnDate(date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun add(appointment: Appointment) {
        withContext(Dispatchers.Default) {
            queries.insertAppointment(
                id = appointment.id,
                type = appointment.type.name,
                title = appointment.title,
                date = appointment.date.toString(),
                time = encodeTime(appointment.time),
                location = appointment.location,
                provider = appointment.provider,
                notes = appointment.notes,
                reminderMinutesBefore = appointment.reminderMinutesBefore.toLong(),
            )
        }
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.Default) { queries.deleteAppointment(id) }
    }

    override suspend fun update(appointment: Appointment) {
        withContext(Dispatchers.Default) {
            queries.updateAppointment(
                type = appointment.type.name,
                title = appointment.title,
                date = appointment.date.toString(),
                time = encodeTime(appointment.time),
                location = appointment.location,
                provider = appointment.provider,
                notes = appointment.notes,
                reminderMinutesBefore = appointment.reminderMinutesBefore.toLong(),
                id = appointment.id,
            )
        }
    }

    override suspend fun getAll(): List<Appointment> =
        withContext(Dispatchers.Default) {
            queries.selectAll().executeAsList().map { it.toDomain() }
        }

    override suspend fun getById(id: String): Appointment? =
        withContext(Dispatchers.Default) {
            queries.selectById(id).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getOnDate(date: LocalDate): List<Appointment> =
        withContext(Dispatchers.Default) {
            queries.selectOnDate(date.toString())
                .executeAsList()
                .map { it.toDomain() }
        }
}

// ── Mappers ────────────────────────────────────────────────────────

private fun AppointmentEntity.toDomain(): Appointment =
    Appointment(
        id = id,
        type = AppointmentType.valueOf(type),
        title = title,
        date = LocalDate.parse(date),
        time = decodeTime(time),
        location = location,
        provider = provider,
        notes = notes,
        reminderMinutesBefore = reminderMinutesBefore.toInt(),
    )

internal fun encodeTime(time: LocalTime): String =
    "${time.hour.pad2()}:${time.minute.pad2()}"

internal fun decodeTime(raw: String): LocalTime {
    val parts = raw.split(":")
    return LocalTime(parts[0].toInt(), parts[1].toInt())
}

private fun Int.pad2(): String = toString().padStart(2, '0')
