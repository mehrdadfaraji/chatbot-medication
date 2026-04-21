package com.example.chatbot.medication.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.example.chatbot.medication.db.MediAlarmDatabase
import com.example.chatbot.medication.db.MedicationAlarmEntity
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarm
import com.example.chatbot.medication.domain.repository.MedicationAlarmRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Persistent implementation of [MedicationAlarmRepository] backed by
 * SQLDelight + SQLite.
 *
 * ### Reactive observation
 *
 * `asFlow().mapToList(...)` subscribes to the underlying SQLDelight
 * query — SQLDelight re-runs the query and re-emits every time
 * **any** write touches a table the query reads from. That means
 * adding an alarm fans out to both [observeAll] and
 * [observeActiveOnDate] subscribers on the next tick, so the Home
 * and Schedule screens re-render without any manual reload hook.
 * This contract is exactly what [InMemoryMedicationRepository]
 * provided, so the call-sites (VMs) need no changes.
 *
 * ### Dispatcher choice
 *
 * SQLite reads/writes are blocking. We push them to
 * [Dispatchers.Default] (via `mapToList` for observation,
 * `withContext` for mutators / one-shot reads) so the Main thread
 * is never blocked by a query. We avoid `Dispatchers.IO` here
 * because it isn't publicly exposed in common code for this
 * coroutines build; Default is fine — our queries are small,
 * millisecond-scale operations against a local file, not the kind
 * of many-concurrent-blocking-calls workload that benefits from
 * IO's elastic thread pool. The `suspend` shape of the interface
 * is already in place, so callers don't change.
 *
 * ### Encoding choices
 *
 *  * Times — [toDomain] decodes `"[\"08:00\",\"20:00\"]"` into
 *    `List<LocalTime>`. We own the encode/decode rather than leaning
 *    on `kotlinx.serialization.Json` so the stored format is
 *    readable-by-hand in `sqlite3` and we don't pull the Json
 *    dependency into the hot path.
 *  * Dates — `LocalDate.toString()` is ISO-8601, which is exactly
 *    what `LocalDate.parse` accepts. Zero adapter code.
 *  * `isActive` — Long-encoded boolean; `1L` is truthy.
 */
class SqlDelightMedicationRepository(
    database: MediAlarmDatabase,
) : MedicationAlarmRepository {

    private val queries = database.medicationAlarmQueries

    override fun observeAll(): Flow<List<MedicationAlarm>> =
        queries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeActiveOnDate(date: LocalDate): Flow<List<MedicationAlarm>> =
        queries.selectActiveOnDate(date.toString())
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun add(alarm: MedicationAlarm) {
        withContext(Dispatchers.Default) {
            queries.insertAlarm(
                id = alarm.id,
                name = alarm.medicationName,
                dosage = alarm.dosage,
                frequency = alarm.frequency.name,
                times = encodeTimes(alarm.times),
                startDate = alarm.startDate.toString(),
                endDate = alarm.endDate.toString(),
                notes = alarm.notes,
            )
        }
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.Default) { queries.deleteAlarm(id) }
    }

    override suspend fun update(alarm: MedicationAlarm) {
        withContext(Dispatchers.Default) {
            queries.updateAlarm(
                name = alarm.medicationName,
                dosage = alarm.dosage,
                frequency = alarm.frequency.name,
                times = encodeTimes(alarm.times),
                startDate = alarm.startDate.toString(),
                endDate = alarm.endDate.toString(),
                notes = alarm.notes,
                id = alarm.id,
            )
        }
    }

    override suspend fun getAll(): List<MedicationAlarm> =
        withContext(Dispatchers.Default) {
            queries.selectAll().executeAsList().map { it.toDomain() }
        }

    override suspend fun getById(id: String): MedicationAlarm? =
        withContext(Dispatchers.Default) {
            queries.selectById(id).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getActiveOnDate(date: LocalDate): List<MedicationAlarm> =
        withContext(Dispatchers.Default) {
            queries.selectActiveOnDate(date.toString())
                .executeAsList()
                .map { it.toDomain() }
        }
}

// ── Mappers ────────────────────────────────────────────────────────

/**
 * Row → domain. Kept at file scope (not inside the class) so unit
 * tests can exercise the mapping without instantiating the
 * repository or spinning up a driver.
 */
private fun MedicationAlarmEntity.toDomain(): MedicationAlarm =
    MedicationAlarm(
        id = id,
        medicationName = name,
        dosage = dosage,
        frequency = Frequency.valueOf(frequency),
        times = decodeTimes(times),
        startDate = LocalDate.parse(startDate),
        endDate = LocalDate.parse(endDate),
        notes = notes,
        isActive = isActive == 1L,
    )

/**
 * `List<LocalTime>` → `"[\"08:00\",\"14:00\",\"20:00\"]"`.
 *
 * Hand-rolled JSON encoding: the payload is constrained (only
 * `HH:MM` strings, never any embedded quotes or commas) so using
 * `kotlinx.serialization.Json` here is overkill and the string form
 * stays readable in a SQLite REPL.
 */
internal fun encodeTimes(times: List<LocalTime>): String =
    times.joinToString(prefix = "[", postfix = "]") { t ->
        "\"${t.hour.pad2()}:${t.minute.pad2()}\""
    }

/**
 * Inverse of [encodeTimes]. Tolerates an empty list (`"[]"`) and
 * whitespace from an earlier hand-edited row.
 */
internal fun decodeTimes(encoded: String): List<LocalTime> {
    val inner = encoded.trim().removePrefix("[").removeSuffix("]")
    if (inner.isBlank()) return emptyList()
    return inner.split(",").map { raw ->
        val hhmm = raw.trim().removeSurrounding("\"")
        val parts = hhmm.split(":")
        LocalTime(parts[0].toInt(), parts[1].toInt())
    }
}

private fun Int.pad2(): String = toString().padStart(2, '0')
