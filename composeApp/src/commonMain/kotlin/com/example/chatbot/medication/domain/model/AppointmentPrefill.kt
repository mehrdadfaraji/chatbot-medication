package com.example.chatbot.medication.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.serializers.LocalDateIso8601Serializer
import kotlinx.datetime.serializers.LocalTimeIso8601Serializer
import kotlinx.serialization.Serializable

/**
 * Draft values for the `AddAppointmentScreen` form, produced by the
 * unified AI parser when the user types something the intent
 * classifier labels `APPOINTMENT` ("Dentist checkup Friday at 2:30pm").
 *
 * Parallels [MedicationAlarmPrefill] deliberately: both carry
 * [originalText] so the form can render the "Based on ‘…’" AI banner,
 * neither carries an [Appointment.id] (only assigned on save), and
 * both are `@Serializable` so they round-trip cleanly if we swap the
 * custom nav state holder for a stringly-typed library later.
 *
 * [reminderMinutesBefore] defaults to 30 so the parser can omit it
 * when the user didn't say anything about lead time; the form's
 * chip row picks up the default value on render.
 */
@Serializable
data class AppointmentPrefill(
    val originalText: String,
    val type: AppointmentType,
    val title: String,
    @Serializable(with = LocalDateIso8601Serializer::class) val date: LocalDate,
    @Serializable(with = LocalTimeIso8601Serializer::class) val time: LocalTime,
    val location: String = "",
    val provider: String = "",
    val notes: String = "",
    val reminderMinutesBefore: Int = 30,
)
