package com.example.chatbot.medication.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.serializers.LocalDateIso8601Serializer
import kotlinx.datetime.serializers.LocalTimeIso8601Serializer
import kotlinx.serialization.Serializable

/**
 * Draft values for the `AddAlarmScreen` form, produced either by:
 *  - the AI parser (Phase 4) — when the user types "Amoxicillin
 *    500mg 3x daily for 7 days starting tomorrow" on the AI screen,
 *  - or copy-on-edit from an existing alarm the user wants to tweak.
 *
 * The form then pre-fills every field from this object and the user
 * either saves-as-is or edits before committing.
 *
 * ### Why a separate type from [MedicationAlarm]
 *
 *  - Carries [originalText], the raw natural-language string the user
 *    typed into the AI. The form surfaces that above the fields
 *    ("Based on ‘…’") so the user can tell what the parser saw. A
 *    saved alarm doesn't need that context, but a draft does.
 *  - Has no `id` or `isActive` — those only make sense post-save.
 *  - Is `@Serializable` so it can be JSON-encoded across a navigation
 *    boundary if we ever swap the hand-rolled nav state holder for a
 *    library that requires stringly-typed arguments.
 *
 * Date / time fields go through the ISO serializers explicitly
 * (instead of relying on kotlinx-datetime's default serializer
 * discovery) to keep the JSON shape pinned even when the library
 * changes its default representation.
 */
@Serializable
data class MedicationAlarmPrefill(
    val originalText: String,
    val name: String,
    val dosage: String,
    val frequency: Frequency,
    val times: List<@Serializable(with = LocalTimeIso8601Serializer::class) LocalTime>,
    @Serializable(with = LocalDateIso8601Serializer::class) val startDate: LocalDate,
    @Serializable(with = LocalDateIso8601Serializer::class) val endDate: LocalDate,
    val notes: String = "",
)
