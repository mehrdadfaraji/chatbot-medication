package com.example.chatbot.medication.data

import com.example.chatbot.data.ondevice.NerClient
import com.example.chatbot.data.ondevice.NerEntity
import com.example.chatbot.medication.data.remote.ParseResult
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

/**
 * Offline equivalent of [com.example.chatbot.medication.data.remote.HealthParserRepository].
 *
 * Instead of sending user text to Groq and decoding JSON, this parser:
 *   1. Runs the text through the on-device [NerClient] (fine-tuned
 *      NeuroBERT-Mini exported to quantized ONNX).
 *   2. Groups the extracted [NerEntity] objects by label.
 *   3. Determines the health intent from which label types are present.
 *   4. Constructs the same [ParseResult] sealed variants the UI already
 *      knows how to render — no UI changes required.
 *
 * ### Confidence scoring
 *
 * NER is deterministic (no temperature), so we use a rule-based proxy:
 *  - All required entity types found → 0.85 (above the 0.80 threshold).
 *  - Optional entities missing → 0.70 (triggers the clarification dialog).
 *
 * ### Limitations
 *
 *  - Date/time handling: the NER model extracts *relative* strings like
 *    "next Monday" or "for 7 days" as raw text.  We parse simple numeric
 *    patterns; complex natural-language dates fall back to today + 7 days.
 *  - The model must be present as an asset (`medical_ner_model.onnx` +
 *    `vocab.txt` in the project's `model/` directory).  If absent, every
 *    call returns [ParseResult.ParseError] and the DI layer won't offer
 *    this parser anyway.
 */
class OnDeviceHealthParser(
    private val nerClient: NerClient,
    private val today: () -> LocalDate = ::todayDate,
) {

    /**
     * Parse [userInput] fully on-device and return a [ParseResult].
     *
     * This is a blocking call — run it on a background dispatcher
     * (the ViewModel already uses `viewModelScope`).
     */
    fun parse(userInput: String): ParseResult {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty()) {
            return ParseResult.ParseError("Tell me about your medication or appointment first.")
        }

        val entities = try {
            nerClient.extractEntities(trimmed)
        } catch (e: Throwable) {
            return ParseResult.ParseError("On-device model error: ${e.message}")
        }

        if (entities.isEmpty()) {
            return ParseResult.NotHealthRelated
        }

        val byLabel: Map<String, List<NerEntity>> = entities.groupBy { it.label }
        val labels: Set<String> = byLabel.keys

        val intent = when {
            labels.any { it in MEDICATION_LABELS } -> Intent.MEDICATION
            labels.any { it in APPOINTMENT_LABELS } -> Intent.APPOINTMENT
            PAIN_TYPE_LABEL in labels || INTENSITY_LABEL in labels -> Intent.PAIN
            ACTIVITY_LABELS.any { it in labels } -> Intent.ACTIVITY
            SLEEP_LABELS.any { it in labels } -> Intent.SLEEP
            BODY_PART_LABEL in labels -> Intent.STIFFNESS
            else -> Intent.UNKNOWN
        }

        return when (intent) {
            Intent.MEDICATION   -> buildMedicationResult(byLabel, trimmed)
            Intent.APPOINTMENT  -> buildAppointmentResult(byLabel, trimmed)
            Intent.PAIN         -> buildPainResult(byLabel)
            Intent.STIFFNESS    -> buildStiffnessResult(byLabel)
            Intent.ACTIVITY     -> buildActivityResult(byLabel)
            Intent.SLEEP        -> buildSleepResult(byLabel)
            Intent.UNKNOWN      -> ParseResult.NotHealthRelated
        }
    }

    // ── Medication ────────────────────────────────────────────────────────────

    private fun buildMedicationResult(
        byLabel: Map<String, List<NerEntity>>,
        originalText: String,
    ): ParseResult {
        val anchor     = today()
        val drugText   = byLabel["DRUG"]?.first()?.text ?: ""
        val dosageText = byLabel["DOSAGE"]?.first()?.text ?: ""
        val freqText   = byLabel["FREQUENCY"]?.first()?.text ?: ""
        val durText    = byLabel["DURATION"]?.first()?.text ?: ""

        val frequency  = parseFrequency(freqText) ?: Frequency.ONCE_DAILY
        val durationDays = parseDurationDays(durText).takeIf { it > 0 } ?: 7
        val startDate  = anchor
        val endDate    = startDate.plusDays(durationDays)
        val times      = defaultTimesFor(frequency)

        val prefill = MedicationAlarmPrefill(
            originalText = originalText,
            name         = drugText.trim().ifBlank { "Unknown medication" },
            dosage       = dosageText.trim(),
            frequency    = frequency,
            times        = times,
            startDate    = startDate,
            endDate      = endDate,
            notes        = "",
        )

        // Confident if drug name was found; clarification if only supporting fields
        val confidence = if (drugText.isNotBlank()) HIGH_CONFIDENCE else LOW_CONFIDENCE
        return if (confidence >= CONFIDENCE_THRESHOLD) {
            ParseResult.MedicationSuccess(prefill, confidence)
        } else {
            ParseResult.MedicationSuccessWithClarification(prefill, confidence)
        }
    }

    // ── Appointment ───────────────────────────────────────────────────────────

    private fun buildAppointmentResult(
        byLabel: Map<String, List<NerEntity>>,
        originalText: String,
    ): ParseResult {
        val anchor       = today()
        val typeText     = byLabel["APPT_TYPE"]?.first()?.text ?: ""
        val locationText = byLabel["APPT_LOCATION"]?.first()?.text ?: ""
        val reminderText = byLabel["REMINDER_TIME"]?.first()?.text ?: ""

        val apptType    = parseAppointmentType(typeText)
        val title       = typeText.trim().ifBlank { apptType.label }
        val date        = anchor.plusDays(1)      // "next" appointment defaults to tomorrow
        val time        = LocalTime(9, 0)
        val reminder    = parseReminderMinutes(reminderText).takeIf { it > 0 } ?: 30

        val prefill = AppointmentPrefill(
            originalText         = originalText,
            type                 = apptType,
            title                = title,
            date                 = date,
            time                 = time,
            location             = locationText.trim(),
            provider             = "",
            notes                = "",
            reminderMinutesBefore = reminder,
        )

        val confidence = if (typeText.isNotBlank()) HIGH_CONFIDENCE else LOW_CONFIDENCE
        return if (confidence >= CONFIDENCE_THRESHOLD) {
            ParseResult.AppointmentSuccess(prefill, confidence)
        } else {
            ParseResult.AppointmentSuccessWithClarification(prefill, confidence)
        }
    }

    // ── Pain ──────────────────────────────────────────────────────────────────

    @OptIn(ExperimentalTime::class)
    private fun buildPainResult(byLabel: Map<String, List<NerEntity>>): ParseResult {
        val locationText  = byLabel["BODY_PART"]?.first()?.text ?: ""
        val painTypeText  = byLabel["PAIN_TYPE"]?.first()?.text ?: ""
        val intensityText = byLabel["INTENSITY"]?.first()?.text ?: ""

        val entry = PainEntry(
            id        = generateUuid(),
            location  = locationText.trim().ifBlank { "Unspecified" },
            type      = parsePainType(painTypeText),
            intensity = parseIntensity(intensityText),
            notes     = "",
            loggedAt  = Clock.System.now(),
        )

        val confidence = if (intensityText.isNotBlank() || locationText.isNotBlank())
            HIGH_CONFIDENCE else LOW_CONFIDENCE
        return if (confidence >= CONFIDENCE_THRESHOLD) {
            ParseResult.PainSuccess(entry, confidence)
        } else {
            ParseResult.PainSuccessWithClarification(entry, confidence)
        }
    }

    // ── Stiffness ─────────────────────────────────────────────────────────────

    @OptIn(ExperimentalTime::class)
    private fun buildStiffnessResult(byLabel: Map<String, List<NerEntity>>): ParseResult {
        val locationText = byLabel["BODY_PART"]?.first()?.text ?: ""

        val entry = StiffnessEntry(
            id             = generateUuid(),
            location       = locationText.trim().ifBlank { "Unspecified" },
            movementAbility = MovementAbility.MODERATE_MOVEMENT,
            notes          = "",
            loggedAt       = Clock.System.now(),
        )

        return ParseResult.StiffnessSuccess(entry, HIGH_CONFIDENCE)
    }

    // ── Activity ──────────────────────────────────────────────────────────────

    @OptIn(ExperimentalTime::class)
    private fun buildActivityResult(byLabel: Map<String, List<NerEntity>>): ParseResult {
        val kindText     = byLabel["ACTIVITY_TYPE"]?.first()?.text ?: ""
        val distText     = byLabel["DISTANCE"]?.first()?.text ?: ""
        val durTimeText  = byLabel["DURATION_TIME"]?.first()?.text ?: ""

        val entry = ActivityEntry(
            id              = generateUuid(),
            kind            = parseActivityKind(kindText),
            distanceKm      = parseDistanceKm(distText),
            durationMinutes = parseDurationMinutes(durTimeText),
            sessions        = 1,
            notes           = "",
            loggedAt        = Clock.System.now(),
        )

        val confidence = if (kindText.isNotBlank()) HIGH_CONFIDENCE else LOW_CONFIDENCE
        return if (confidence >= CONFIDENCE_THRESHOLD) {
            ParseResult.ActivitySuccess(entry, confidence)
        } else {
            ParseResult.ActivitySuccessWithClarification(entry, confidence)
        }
    }

    // ── Sleep ─────────────────────────────────────────────────────────────────

    @OptIn(ExperimentalTime::class)
    private fun buildSleepResult(byLabel: Map<String, List<NerEntity>>): ParseResult {
        val durationText = byLabel["SLEEP_DURATION"]?.first()?.text ?: ""
        val qualityText  = byLabel["SLEEP_QUALITY"]?.first()?.text ?: ""

        val entry = SleepEntry(
            id       = generateUuid(),
            duration = parseSleepDuration(durationText),
            quality  = parseSleepQuality(qualityText),
            notes    = "",
            loggedAt = Clock.System.now(),
        )

        val hasBoth    = durationText.isNotBlank() && qualityText.isNotBlank()
        val confidence = if (hasBoth) HIGH_CONFIDENCE else LOW_CONFIDENCE
        return if (confidence >= CONFIDENCE_THRESHOLD) {
            ParseResult.SleepSuccess(entry, confidence)
        } else {
            ParseResult.SleepSuccessWithClarification(entry, confidence)
        }
    }

    // ── Entity-to-domain mappers ───────────────────────────────────────────────

    private fun parseFrequency(text: String): Frequency? {
        val t = text.lowercase()
        return when {
            t.contains("once") || (t.contains("daily") && !t.contains("twice")) ||
                t.contains("1x") || t.contains("one time") -> Frequency.ONCE_DAILY
            t.contains("twice") || t.contains("2x") || t.contains("two times") ||
                t.contains("2 times") -> Frequency.TWICE_DAILY
            t.contains("three") || t.contains("3x") || t.contains("3 times") ||
                t.contains("thrice") -> Frequency.THREE_TIMES_DAILY
            t.contains("four") || t.contains("4x") || t.contains("4 times") ->
                Frequency.FOUR_TIMES_DAILY
            t.isEmpty() -> null
            else -> Frequency.ONCE_DAILY  // safe default
        }
    }

    private fun parseDurationDays(text: String): Int {
        val num = Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 0
        return when {
            text.contains("month", ignoreCase = true) -> num * 30
            text.contains("week",  ignoreCase = true) -> num * 7
            else                                       -> num   // assume days
        }
    }

    private fun parseAppointmentType(text: String): AppointmentType {
        val t = text.lowercase()
        return when {
            t.contains("dentist") || t.contains("dental") -> AppointmentType.DENTIST
            t.contains("eye") || t.contains("optom") || t.contains("vision") -> AppointmentType.EYE_CARE
            t.contains("therapy") || t.contains("therapist") || t.contains("physio") ||
                t.contains("counsel") -> AppointmentType.THERAPY
            t.contains("lab") || t.contains("blood") || t.contains("test") ||
                t.contains("scan") || t.contains("mri") || t.contains("x-ray") ||
                t.contains("xray") -> AppointmentType.LAB_TEST
            t.contains("doctor") || t.contains("gp") || t.contains("physician") ||
                t.contains("specialist") -> AppointmentType.DOCTOR
            else -> AppointmentType.CUSTOM
        }
    }

    private fun parseReminderMinutes(text: String): Int {
        val num = Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 30
        return if (text.contains("hour", ignoreCase = true)) num * 60 else num
    }

    private fun parsePainType(text: String): PainType {
        val t = text.lowercase()
        return when {
            t.contains("sharp") -> PainType.SHARP
            t.contains("stab")  -> PainType.STABBING
            t.contains("dull") || t.contains("ach") -> PainType.DULL
            t.contains("burn")  -> PainType.BURNING
            t.contains("throb") -> PainType.THROBBING
            t.contains("cramp") -> PainType.CRAMPING
            else                -> PainType.OTHER
        }
    }

    private fun parseIntensity(text: String): Int {
        val num = Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 5
        return num.coerceIn(1, 10)
    }

    private fun parseActivityKind(text: String): ActivityKind {
        val t = text.lowercase()
        return when {
            t.contains("walk") && t.contains("run")  -> ActivityKind.BOTH
            t.contains("run") || t.contains("jog")   -> ActivityKind.RUN
            t.contains("walk") || t.contains("stroll") -> ActivityKind.WALK
            else -> ActivityKind.RUN
        }
    }

    private fun parseDistanceKm(text: String): Double {
        val num = Regex("\\d+(?:\\.\\d+)?").find(text)?.value?.toDoubleOrNull() ?: 0.0
        return if (text.contains("mile", ignoreCase = true)) num * 1.609 else num
    }

    private fun parseDurationMinutes(text: String): Int {
        val num = Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 0
        return if (text.contains("hour", ignoreCase = true)) num * 60 else num
    }

    private fun parseSleepDuration(text: String): SleepDuration {
        val hours = Regex("\\d+").find(text)?.value?.toIntOrNull()
        return when {
            hours == null || hours < 4  -> SleepDuration.LESS_THAN_4
            hours < 5                   -> SleepDuration.FOUR_TO_FIVE
            hours < 7                   -> SleepDuration.FIVE_TO_SIX
            hours < 9                   -> SleepDuration.SEVEN_TO_EIGHT
            hours < 11                  -> SleepDuration.NINE_TO_TEN
            else                        -> SleepDuration.MORE_THAN_10
        }
    }

    private fun parseSleepQuality(text: String): SleepQuality {
        val t = text.lowercase()
        return when {
            t.contains("very poor") || t.contains("terrible") || t.contains("awful") ->
                SleepQuality.VERY_POOR
            t.contains("poor") || t.contains("bad") ->
                SleepQuality.POOR
            t.contains("perfect") || t.contains("great") || t.contains("excellent") ->
                SleepQuality.PERFECT
            t.contains("good") || t.contains("well") ->
                SleepQuality.GOOD
            else ->
                SleepQuality.OK
        }
    }

    private fun defaultTimesFor(frequency: Frequency): List<LocalTime> = when (frequency) {
        Frequency.ONCE_DAILY        -> listOf(LocalTime(8, 0))
        Frequency.TWICE_DAILY       -> listOf(LocalTime(8, 0), LocalTime(20, 0))
        Frequency.THREE_TIMES_DAILY -> listOf(LocalTime(8, 0), LocalTime(14, 0), LocalTime(20, 0))
        Frequency.FOUR_TIMES_DAILY  -> listOf(LocalTime(8, 0), LocalTime(12, 0), LocalTime(16, 0), LocalTime(20, 0))
        Frequency.CUSTOM            -> emptyList()
    }

    // ── Constants ─────────────────────────────────────────────────────────────

    private enum class Intent { MEDICATION, APPOINTMENT, PAIN, STIFFNESS, ACTIVITY, SLEEP, UNKNOWN }

    companion object {
        private const val HIGH_CONFIDENCE      = 0.85
        private const val LOW_CONFIDENCE       = 0.70
        private const val CONFIDENCE_THRESHOLD = 0.80

        private val MEDICATION_LABELS  = setOf("DRUG", "DOSAGE", "FREQUENCY")
        private val APPOINTMENT_LABELS = setOf("APPT_TYPE", "APPT_LOCATION", "REMINDER_TIME")
        private const val PAIN_TYPE_LABEL  = "PAIN_TYPE"
        private const val INTENSITY_LABEL  = "INTENSITY"
        private const val BODY_PART_LABEL  = "BODY_PART"
        private val ACTIVITY_LABELS    = setOf("ACTIVITY_TYPE", "DISTANCE", "DURATION_TIME")
        private val SLEEP_LABELS       = setOf("SLEEP_DURATION", "SLEEP_QUALITY")
    }
}
