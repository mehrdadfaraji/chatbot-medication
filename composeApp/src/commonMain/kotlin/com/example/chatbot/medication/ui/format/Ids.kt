package com.example.chatbot.medication.ui.format

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Stable identifier generator for newly-created domain objects.
 *
 * Uses [kotlin.uuid.Uuid] so there's no `expect`/`actual` shim, no
 * `java.util.UUID` dependency on Android, and no `NSUUID` bridge on
 * iOS — the same code runs on every target. It's still marked
 * experimental in Kotlin 2.3.20, so the opt-in is hoisted here rather
 * than leaking into every caller.
 *
 * Output shape is the canonical 8-4-4-4-12 hex string (e.g.
 * `"c5a2f4a1-4d8f-4e3d-9a7c-13a0a2c6a0b1"`) which is what
 * [com.example.chatbot.medication.domain.model.MedicationAlarm.id]
 * expects.
 */
@OptIn(ExperimentalUuidApi::class)
fun generateUuid(): String = Uuid.random().toString()
