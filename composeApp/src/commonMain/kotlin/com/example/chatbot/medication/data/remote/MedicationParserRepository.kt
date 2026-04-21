package com.example.chatbot.medication.data.remote

import com.example.chatbot.domain.AiRepository
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.Role
import com.example.chatbot.medication.data.remote.dto.MedicationParseResponse
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.format.generateUuid
import com.example.chatbot.medication.ui.format.plusDays
import com.example.chatbot.medication.ui.format.todayDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Turns natural-language medication descriptions into a structured
 * [MedicationAlarmPrefill] by delegating to an [AiRepository] (the DI
 * layer wires a Groq-backed instance pinned at `temperature = 0.1`
 * and `max_tokens = 400`).
 *
 * ### Why a separate repository instead of extending [AiRepository]
 *
 * The chat feature streams creative text token-by-token and wants the
 * router's online/offline fallback. Parsing is different on every
 * axis:
 *  - We need the *complete* JSON before we can decode it, so there's
 *    nothing to stream to the UI mid-flight.
 *  - We need a pinned system prompt + low temperature + a small
 *    max_tokens cap; these don't make sense for open-ended chat.
 *  - On-device Gemma 2B INT4 is small enough that reliable JSON
 *    extraction is a stretch goal, not a shipping feature. Parsing
 *    is online-only in v1.
 *
 * So the parser takes a plain [AiRepository] (a dedicated
 * `GroqRepository` instance from DI) and owns the "collect everything,
 * strip fences, deserialize leniently" flow.
 *
 * ### Prompt freshness
 *
 * [today] is a `() -> LocalDate` rather than a `LocalDate` so the
 * prompt is regenerated per call. That way a device that sits idle
 * across midnight still gets "today = YYYY-MM-DD" right — without
 * the DI layer having to rebuild the whole repository graph on a
 * timer.
 */
class MedicationParserRepository(
    private val aiRepository: AiRepository,
    private val today: () -> LocalDate = ::todayDate,
) {

    suspend fun parse(userInput: String): ParseResult {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty()) {
            return ParseResult.ParseError("Tell me about your medication first.")
        }

        val anchor = today()
        val history = listOf(
            Message(
                id = generateUuid(),
                role = Role.System,
                content = MedicationParserPrompt.build(anchor),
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

        val dto = try {
            LENIENT_JSON.decodeFromString<MedicationParseResponse>(cleaned)
        } catch (_: SerializationException) {
            return ParseResult.ParseError(
                "I couldn't understand the response. Could you rephrase?",
            )
        } catch (_: IllegalArgumentException) {
            return ParseResult.ParseError(
                "I couldn't understand the response. Could you rephrase?",
            )
        }

        if (dto.error == "NOT_MEDICATION") {
            return ParseResult.NotMedication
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

        val clarify = dto.clarificationNeeded || dto.confidence < CONFIDENCE_THRESHOLD
        return if (clarify) {
            ParseResult.SuccessWithClarification(prefill, dto.confidence)
        } else {
            ParseResult.Success(prefill, dto.confidence)
        }
    }

    /**
     * Strip any markdown fencing the model adds despite the
     * "JSON only" instruction (```json ... ```), plus any preamble /
     * trailing chatter before/after the first `{...}` block. We do a
     * brace-matching scan instead of a greedy regex so a nested
     * object in `notes` doesn't confuse the slice.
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
         * Confidence below this flips [ParseResult.Success] to
         * [ParseResult.SuccessWithClarification], prompting the UI
         * to ask the user to double-check. Pinned at 0.8 based on
         * hand-testing the v1 prompt — values at 0.85-0.98 were
         * almost always correct; 0.6-0.8 had intermittent issues.
         */
        const val CONFIDENCE_THRESHOLD: Double = 0.8

        /**
         * `isLenient` accepts minor JSON quirks models sometimes
         * emit (unquoted keys, trailing commas). `ignoreUnknownKeys`
         * means a prompt evolution that adds a field doesn't crash
         * the old app. `coerceInputValues` replaces mis-typed nulls
         * with our default values from [MedicationParseResponse].
         */
        private val LENIENT_JSON = Json {
            isLenient = true
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}
