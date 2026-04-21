package com.example.chatbot.medication.data.remote

import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.Role
import com.example.chatbot.medication.data.remote.dto.ActivityParseData
import com.example.chatbot.medication.data.remote.dto.AppointmentParseData
import com.example.chatbot.medication.data.remote.dto.HealthParseEnvelope
import com.example.chatbot.medication.data.remote.dto.MedicationParseData
import com.example.chatbot.medication.data.remote.dto.PainParseData
import com.example.chatbot.medication.data.remote.dto.SleepParseData
import com.example.chatbot.medication.data.remote.dto.StiffnessParseData
import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.domain.model.AppointmentType
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.ActivityKind
import com.example.chatbot.medication.domain.model.trackers.MovementAbility
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.PainType
import com.example.chatbot.medication.domain.model.trackers.SleepDuration
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.SleepQuality
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry
import com.example.chatbot.medication.ui.format.generateUuid
import com.example.chatbot.medication.ui.format.plusDays
import com.example.chatbot.medication.ui.format.todayDate
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * Unified parser for the medication-alarm app's "Add via AI" screen.
 *
 * v2 adds an intent-classification layer on top of what v1 did:
 * the model first decides whether the user's message is about a
 * medication, an appointment, or neither, *then* extracts the
 * matching schema. The two flows share a single repository so
 * prompt, HTTP client, retries, and error-mapping stay in one place.
 *
 * ### Why a separate repository instead of extending [AiRepository]
 *
 * The chat feature streams creative text token-by-token and wants
 * the router's online/offline fallback. Parsing is different on
 * every axis:
 *  - We need the *complete* JSON before we can decode it, so
 *    there's nothing to stream to the UI mid-flight.
 *  - We need a pinned system prompt + low temperature + a small
 *    max_tokens cap; these don't make sense for open-ended chat.
 *  - On-device Gemma 2B INT4 is small enough that reliable JSON
 *    extraction is a stretch goal, not a shipping feature. Parsing
 *    is online-only in v1.
 *
 * So the parser takes a plain [AiRepository] (a dedicated
 * `GroqRepository` instance from DI) and owns the "collect
 * everything, strip fences, deserialize leniently, branch on
 * intent" flow.
 *
 * ### Prompt freshness
 *
 * [today] is a `() -> LocalDate` rather than a `LocalDate` so the
 * prompt is regenerated per call. A device that sits idle across
 * midnight still gets "today = YYYY-MM-DD" right — without the DI
 * layer having to rebuild the whole repository graph on a timer.
 */
class HealthParserRepository(
    private val aiRepository: AiRepository,
    private val today: () -> LocalDate = ::todayDate,
) {

    suspend fun parse(userInput: String): ParseResult {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty()) {
            return ParseResult.ParseError("Tell me about your medication or appointment first.")
        }

        val anchor = today()
        val history = listOf(
            Message(
                id = generateUuid(),
                role = Role.System,
                content = HealthAssistantPrompt.build(anchor),
                createdAt = 0L,
            ),
            Message(
                id = generateUuid(),
                role = Role.User,
                content = trimmed,
                createdAt = 0L,
            ),
        )

        val buffer = StringBuilder()
        try {
            aiRepository.sendMessage(history).collect { chunk -> buffer.append(chunk) }
        } catch (e: Throwable) {
            return ParseResult.NetworkError(e.message ?: "Network error")
        }

        return decode(buffer.toString(), anchor, trimmed)
    }

    private fun decode(raw: String, anchor: LocalDate, originalText: String): ParseResult {
        val cleaned = stripFencesAndNoise(raw)
        if (cleaned.isEmpty()) {
            return ParseResult.ParseError("The model returned an empty reply. Please try again.")
        }

        val envelope = try {
            LENIENT_JSON.decodeFromString<HealthParseEnvelope>(cleaned)
        } catch (_: SerializationException) {
            return ParseResult.ParseError(
                "I couldn't understand the response. Could you rephrase?",
            )
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError(
                "I couldn't understand the response. Could you rephrase?",
            )
        }

        return when (envelope.intent.trim().uppercase()) {
            "MEDICATION" -> decodeMedication(envelope, envelope.data, anchor, originalText)
            "APPOINTMENT" -> decodeAppointment(envelope, envelope.data, anchor, originalText)
            "PAIN" -> decodePain(envelope, envelope.data)
            "STIFFNESS" -> decodeStiffness(envelope, envelope.data)
            "ACTIVITY" -> decodeActivity(envelope, envelope.data)
            "SLEEP" -> decodeSleep(envelope, envelope.data)
            "UNKNOWN", "" -> ParseResult.NotHealthRelated
            else -> ParseResult.ParseError("Unexpected intent \u201C${envelope.intent}\u201D from the model.")
        }
    }

    // --- Medication branch ----------------------------------------------------

    private fun decodeMedication(
        envelope: HealthParseEnvelope,
        data: JsonElement?,
        anchor: LocalDate,
        originalText: String,
    ): ParseResult {
        if (data == null) {
            return ParseResult.ParseError("The AI said medication but didn't send any details.")
        }
        val dto = try {
            LENIENT_JSON.decodeFromJsonElement(MedicationParseData.serializer(), data)
        } catch (_: SerializationException) {
            return ParseResult.ParseError("I couldn't read the medication details. Could you rephrase?")
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError("I couldn't read the medication details. Could you rephrase?")
        }

        val frequency = mapFrequency(dto.frequency) ?: return ParseResult.ParseError(
            "The model picked an unsupported frequency. Please rephrase.",
        )

        val parsedTimes = dto.times.mapNotNull { parseTime(it) }
        val effectiveTimes = parsedTimes.ifEmpty { defaultTimesFor(frequency) }

        val startDate = parseDate(dto.startDate) ?: anchor
        val endDate = parseDate(dto.endDate) ?: startDate.plusDays(7)

        val prefill = MedicationAlarmPrefill(
            originalText = originalText,
            name = dto.medicationName.trim(),
            dosage = dto.dosage.trim(),
            frequency = frequency,
            times = effectiveTimes,
            startDate = startDate,
            endDate = endDate,
            notes = dto.notes.trim(),
        )

        val clarify = envelope.clarificationNeeded || envelope.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.MedicationSuccessWithClarification(prefill, envelope.confidence)
        } else {
            ParseResult.MedicationSuccess(prefill, envelope.confidence)
        }
    }

    // --- Appointment branch ---------------------------------------------------

    private fun decodeAppointment(
        envelope: HealthParseEnvelope,
        data: JsonElement?,
        anchor: LocalDate,
        originalText: String,
    ): ParseResult {
        if (data == null) {
            return ParseResult.ParseError("The AI said appointment but didn't send any details.")
        }
        val dto = try {
            LENIENT_JSON.decodeFromJsonElement(AppointmentParseData.serializer(), data)
        } catch (_: SerializationException) {
            return ParseResult.ParseError("I couldn't read the appointment details. Could you rephrase?")
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError("I couldn't read the appointment details. Could you rephrase?")
        }

        val type = mapAppointmentType(dto.type)
        val date = parseDate(dto.date) ?: anchor.plusDays(1)
        val time = parseTime(dto.time) ?: DEFAULT_APPOINTMENT_TIME
        // A sensible title falls back to the type's label so the
        // form never renders an empty "TITLE" row if the user said
        // "blood test next Monday 9am" without naming the visit.
        val title = dto.title.trim().ifBlank { type.label }
        val reminder = if (dto.reminderMinutesBefore < 0) 30 else dto.reminderMinutesBefore

        val prefill = AppointmentPrefill(
            originalText = originalText,
            type = type,
            title = title,
            date = date,
            time = time,
            location = dto.location.trim(),
            provider = dto.provider.trim(),
            notes = dto.notes.trim(),
            reminderMinutesBefore = reminder,
        )

        val clarify = envelope.clarificationNeeded || envelope.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.AppointmentSuccessWithClarification(prefill, envelope.confidence)
        } else {
            ParseResult.AppointmentSuccess(prefill, envelope.confidence)
        }
    }

    // --- Pain branch ----------------------------------------------------------

    /**
     * Tracker decoders share the same shape: lenient-deserialize the
     * inner DTO, clamp numeric fields to the domain's valid range,
     * default blank strings to a sentinel, stamp [Clock.System.now]
     * for `loggedAt`, and split `Success` vs `SuccessWithClarification`
     * on the same confidence threshold the reminder branches use.
     *
     * We stamp `loggedAt` here rather than in the UI because the
     * parse is the log-event: the user's free-text message *is* the
     * record, and any latency between parse and user-confirms is
     * within a second or two of "when they said it". If a future
     * feature lets the user backdate a log, we add an optional
     * `loggedAt` field to the DTO and let the UI override.
     */
    @OptIn(ExperimentalTime::class)
    private fun decodePain(
        envelope: HealthParseEnvelope,
        data: JsonElement?,
    ): ParseResult {
        if (data == null) {
            return ParseResult.ParseError("The AI said pain but didn't send any details.")
        }
        val dto = try {
            LENIENT_JSON.decodeFromJsonElement(PainParseData.serializer(), data)
        } catch (_: SerializationException) {
            return ParseResult.ParseError("I couldn't read the pain details. Could you rephrase?")
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError("I couldn't read the pain details. Could you rephrase?")
        }

        val entry = PainEntry(
            id = generateUuid(),
            location = dto.location.trim().ifBlank { "Unspecified" },
            type = mapPainType(dto.type),
            intensity = dto.intensity.coerceIn(1, 10),
            notes = dto.notes.trim(),
            loggedAt = Clock.System.now(),
        )

        val clarify = envelope.clarificationNeeded || envelope.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.PainSuccessWithClarification(entry, envelope.confidence)
        } else {
            ParseResult.PainSuccess(entry, envelope.confidence)
        }
    }

    // --- Stiffness branch -----------------------------------------------------

    @OptIn(ExperimentalTime::class)
    private fun decodeStiffness(
        envelope: HealthParseEnvelope,
        data: JsonElement?,
    ): ParseResult {
        if (data == null) {
            return ParseResult.ParseError("The AI said stiffness but didn't send any details.")
        }
        val dto = try {
            LENIENT_JSON.decodeFromJsonElement(StiffnessParseData.serializer(), data)
        } catch (_: SerializationException) {
            return ParseResult.ParseError("I couldn't read the stiffness details. Could you rephrase?")
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError("I couldn't read the stiffness details. Could you rephrase?")
        }

        val entry = StiffnessEntry(
            id = generateUuid(),
            location = dto.location.trim().ifBlank { "Unspecified" },
            movementAbility = mapMovementAbility(dto.movementAbility),
            notes = dto.notes.trim(),
            loggedAt = Clock.System.now(),
        )

        val clarify = envelope.clarificationNeeded || envelope.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.StiffnessSuccessWithClarification(entry, envelope.confidence)
        } else {
            ParseResult.StiffnessSuccess(entry, envelope.confidence)
        }
    }

    // --- Activity branch ------------------------------------------------------

    @OptIn(ExperimentalTime::class)
    private fun decodeActivity(
        envelope: HealthParseEnvelope,
        data: JsonElement?,
    ): ParseResult {
        if (data == null) {
            return ParseResult.ParseError("The AI said activity but didn't send any details.")
        }
        val dto = try {
            LENIENT_JSON.decodeFromJsonElement(ActivityParseData.serializer(), data)
        } catch (_: SerializationException) {
            return ParseResult.ParseError("I couldn't read the activity details. Could you rephrase?")
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError("I couldn't read the activity details. Could you rephrase?")
        }

        val entry = ActivityEntry(
            id = generateUuid(),
            kind = mapActivityKind(dto.type),
            distanceKm = dto.distanceKm.coerceAtLeast(0.0),
            durationMinutes = dto.durationMinutes.coerceAtLeast(0),
            sessions = dto.sessions.coerceAtLeast(1),
            notes = dto.notes.trim(),
            loggedAt = Clock.System.now(),
        )

        val clarify = envelope.clarificationNeeded || envelope.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.ActivitySuccessWithClarification(entry, envelope.confidence)
        } else {
            ParseResult.ActivitySuccess(entry, envelope.confidence)
        }
    }

    // --- Sleep branch ---------------------------------------------------------

    @OptIn(ExperimentalTime::class)
    private fun decodeSleep(
        envelope: HealthParseEnvelope,
        data: JsonElement?,
    ): ParseResult {
        if (data == null) {
            return ParseResult.ParseError("The AI said sleep but didn't send any details.")
        }
        val dto = try {
            LENIENT_JSON.decodeFromJsonElement(SleepParseData.serializer(), data)
        } catch (_: SerializationException) {
            return ParseResult.ParseError("I couldn't read the sleep details. Could you rephrase?")
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError("I couldn't read the sleep details. Could you rephrase?")
        }

        val entry = SleepEntry(
            id = generateUuid(),
            duration = mapSleepDuration(dto.duration),
            quality = mapSleepQuality(dto.quality),
            notes = dto.notes.trim(),
            loggedAt = Clock.System.now(),
        )

        val clarify = envelope.clarificationNeeded || envelope.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.SleepSuccessWithClarification(entry, envelope.confidence)
        } else {
            ParseResult.SleepSuccess(entry, envelope.confidence)
        }
    }

    // --- Shared helpers -------------------------------------------------------

    /**
     * Strip any markdown fencing the model adds despite the
     * "JSON only" instruction (```json ... ```), plus any preamble
     * / trailing chatter before/after the first `{...}` block. We
     * do a brace-matching scan instead of a greedy regex so a
     * nested object in `notes` doesn't confuse the slice.
     */
    private fun stripFencesAndNoise(raw: String): String {
        val noFence = raw
            .trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val start = noFence.indexOf('{')
        if (start < 0) return ""
        var depth = 0
        for (i in start until noFence.length) {
            when (noFence[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return noFence.substring(start, i + 1)
                }
            }
        }
        return ""
    }

    private fun mapFrequency(raw: String): Frequency? = when (raw.trim().uppercase()) {
        "ONCE_DAILY" -> Frequency.ONCE_DAILY
        "TWICE_DAILY" -> Frequency.TWICE_DAILY
        "THREE_TIMES_DAILY" -> Frequency.THREE_TIMES_DAILY
        "FOUR_TIMES_DAILY" -> Frequency.FOUR_TIMES_DAILY
        "CUSTOM" -> Frequency.CUSTOM
        "" -> null
        else -> null
    }

    /**
     * The appointment enum has a CUSTOM escape hatch, so unknown
     * types fall back rather than reject. That matches the medical
     * reality (a "podiatry" visit isn't one of our canonical
     * chips but still deserves to land on the timeline).
     */
    private fun mapAppointmentType(raw: String): AppointmentType =
        when (raw.trim().uppercase()) {
            "DOCTOR" -> AppointmentType.DOCTOR
            "DENTIST" -> AppointmentType.DENTIST
            "LAB_TEST" -> AppointmentType.LAB_TEST
            "EYE_CARE" -> AppointmentType.EYE_CARE
            "THERAPY" -> AppointmentType.THERAPY
            "CUSTOM" -> AppointmentType.CUSTOM
            else -> AppointmentType.CUSTOM
        }

    /**
     * Tracker enum mappers. Each one has a dedicated fallback value
     * rather than raising an error: the parser's job is "get the
     * user's log into the database"; a model that hallucinates
     * "SLIGHT" for movement ability shouldn't block the whole entry.
     *
     * The fallbacks mirror the domain enums' "neutral" option:
     *  - [PainType.OTHER] for unrecognised sensations (the enum was
     *    designed with this escape hatch; `DULL` would be worse).
     *  - [MovementAbility.MODERATE_MOVEMENT] — the middle bucket, so
     *    a bad mapping doesn't over-state severity either way.
     *  - [ActivityKind.RUN] — the common case; also matches the
     *    DTO's default.
     *  - [SleepDuration.SEVEN_TO_EIGHT] and [SleepQuality.OK] — the
     *    "nothing remarkable" buckets.
     */
    private fun mapPainType(raw: String): PainType =
        when (raw.trim().uppercase()) {
            "SHARP" -> PainType.SHARP
            "DULL" -> PainType.DULL
            "BURNING" -> PainType.BURNING
            "THROBBING" -> PainType.THROBBING
            "STABBING" -> PainType.STABBING
            "CRAMPING" -> PainType.CRAMPING
            "OTHER" -> PainType.OTHER
            else -> PainType.OTHER
        }

    private fun mapMovementAbility(raw: String): MovementAbility =
        when (raw.trim().uppercase()) {
            "NO_MOVEMENT" -> MovementAbility.NO_MOVEMENT
            "LITTLE_MOVEMENT" -> MovementAbility.LITTLE_MOVEMENT
            "MODERATE_MOVEMENT" -> MovementAbility.MODERATE_MOVEMENT
            else -> MovementAbility.MODERATE_MOVEMENT
        }

    private fun mapActivityKind(raw: String): ActivityKind =
        when (raw.trim().uppercase()) {
            "RUN" -> ActivityKind.RUN
            "WALK" -> ActivityKind.WALK
            "BOTH" -> ActivityKind.BOTH
            else -> ActivityKind.RUN
        }

    private fun mapSleepDuration(raw: String): SleepDuration =
        when (raw.trim().uppercase()) {
            "LESS_THAN_4" -> SleepDuration.LESS_THAN_4
            "FOUR_TO_FIVE" -> SleepDuration.FOUR_TO_FIVE
            "FIVE_TO_SIX" -> SleepDuration.FIVE_TO_SIX
            "SEVEN_TO_EIGHT" -> SleepDuration.SEVEN_TO_EIGHT
            "NINE_TO_TEN" -> SleepDuration.NINE_TO_TEN
            "MORE_THAN_10" -> SleepDuration.MORE_THAN_10
            else -> SleepDuration.SEVEN_TO_EIGHT
        }

    private fun mapSleepQuality(raw: String): SleepQuality =
        when (raw.trim().uppercase()) {
            "VERY_POOR" -> SleepQuality.VERY_POOR
            "POOR" -> SleepQuality.POOR
            "OK" -> SleepQuality.OK
            "GOOD" -> SleepQuality.GOOD
            "PERFECT" -> SleepQuality.PERFECT
            else -> SleepQuality.OK
        }

    private fun defaultTimesFor(frequency: Frequency): List<LocalTime> = when (frequency) {
        Frequency.ONCE_DAILY -> listOf(LocalTime(8, 0))
        Frequency.TWICE_DAILY -> listOf(LocalTime(8, 0), LocalTime(20, 0))
        Frequency.THREE_TIMES_DAILY -> listOf(LocalTime(8, 0), LocalTime(14, 0), LocalTime(20, 0))
        Frequency.FOUR_TIMES_DAILY -> listOf(LocalTime(8, 0), LocalTime(12, 0), LocalTime(16, 0), LocalTime(20, 0))
        Frequency.CUSTOM -> emptyList()
    }

    private fun parseTime(raw: String): LocalTime? = try {
        LocalTime.parse(raw.trim())
    } catch (_: IllegalArgumentException) {
        // Fall back to "H:MM" / "HH:MM" scan so "8:00" still parses.
        val parts = raw.trim().split(":")
        if (parts.size >= 2) {
            val h = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) LocalTime(h, m) else null
        } else {
            null
        }
    }

    private fun parseDate(raw: String): LocalDate? = try {
        LocalDate.parse(raw.trim())
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        /**
         * Confidence below this flips a `Success` to
         * `SuccessWithClarification`, prompting the UI to ask the
         * user to double-check. Pinned at 0.8 based on hand-testing
         * the v1 prompt — values at 0.85-0.98 were almost always
         * correct; 0.6-0.8 had intermittent issues.
         */
        const val CONFIDENCE_THRESHOLD: Double = 0.8

        /** Default appointment time when the user didn't state one. */
        private val DEFAULT_APPOINTMENT_TIME: LocalTime = LocalTime(9, 0)

        /**
         * `isLenient` accepts minor JSON quirks models sometimes
         * emit (unquoted keys, trailing commas). `ignoreUnknownKeys`
         * means a prompt evolution that adds a field doesn't crash
         * the old app. `coerceInputValues` replaces mis-typed nulls
         * with our defaults in the DTOs.
         */
        private val LENIENT_JSON = Json {
            isLenient = true
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}
