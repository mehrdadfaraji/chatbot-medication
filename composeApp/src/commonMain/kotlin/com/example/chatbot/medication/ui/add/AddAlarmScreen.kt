package com.example.chatbot.medication.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.chatbot.medication.domain.MedicationScheduler
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.components.AiBanner
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection
import com.example.chatbot.medication.ui.format.formatDate
import com.example.chatbot.medication.ui.format.plusDays
import com.example.chatbot.medication.ui.format.todayDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Input form for creating (or editing, if [prefill] is supplied) a
 * medication alarm.
 *
 * ### State ownership
 *
 * Every editable field is local `remember { mutableStateOf(...) }`
 * state inside this composable. That means:
 *  - Phase 2 can render, interact, and exercise the whole form without
 *    any ViewModel at all,
 *  - when Phase 3 arrives, the ViewModel only needs to take over the
 *    [onSave] lambda and feed in [prefill] — the form itself doesn't
 *    need to change.
 *
 * ### Save callback signature
 *
 * [onSave] takes the raw values, not a constructed [MedicationAlarm],
 * because that construction (generating an id, defaulting `isActive`,
 * computing course length) is the ViewModel's job — not a UI concern.
 *
 * ### What's NOT implemented yet
 *
 *  - Time picker dialog — `onAdd` on [TimeChipRow] currently no-ops.
 *    The `remember`ed time list can still be seeded from the frequency
 *    default or any pre-filled values; adding a custom time comes in
 *    Phase 3 with the time picker composable.
 *  - Date picker dialog — similar story; start/end fields are
 *    read-only and show the defaulted values.
 *  - Client-side validation — [MedicationValidator] exists and will
 *    be wired in in Phase 3 so the UI can flag broken fields.
 */
@Composable
fun AddAlarmScreen(
    prefill: MedicationAlarmPrefill?,
    onSave: (
        name: String,
        dosage: String,
        frequency: Frequency,
        times: List<LocalTime>,
        startDate: LocalDate,
        endDate: LocalDate,
        notes: String,
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { todayDate() }

    var name by remember { mutableStateOf(prefill?.name ?: "") }
    var dosage by remember { mutableStateOf(prefill?.dosage ?: "") }
    var form by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf(prefill?.frequency ?: Frequency.ONCE_DAILY) }
    var times by remember {
        mutableStateOf(
            prefill?.times ?: MedicationScheduler.defaultTimesFor(Frequency.ONCE_DAILY),
        )
    }
    var startDate by remember { mutableStateOf(prefill?.startDate ?: today) }
    var endDate by remember { mutableStateOf(prefill?.endDate ?: today.plusDays(7)) }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Button(
                    onClick = {
                        onSave(name, dosage, frequency, times, startDate, endDate, notes)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(
                        text = "Save Medication Alarm",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                BackHeader(
                    title = if (prefill != null) "Review & Save" else "New Medication",
                    onBack = onBack,
                )
            }

            if (prefill != null) {
                item { AiBanner(originalText = prefill.originalText) }
            }

            item {
                FormField(
                    label = "MEDICATION NAME",
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "e.g. Amoxicillin",
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        FormField(
                            label = "DOSAGE",
                            value = dosage,
                            onValueChange = { dosage = it },
                            placeholder = "e.g. 500mg",
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        FormField(
                            label = "FORM",
                            value = form,
                            onValueChange = { form = it },
                            placeholder = "Capsule",
                        )
                    }
                }
            }

            item {
                FormSection(label = "FREQUENCY") {
                    FrequencySelector(
                        selected = frequency,
                        onSelect = { picked ->
                            frequency = picked
                            if (picked != Frequency.CUSTOM) {
                                times = MedicationScheduler.defaultTimesFor(picked)
                            }
                        },
                    )
                }
            }

            item {
                FormSection(label = "ALARM TIMES") {
                    TimeChipRow(
                        times = times,
                        onRemove = { removed -> times = times - removed },
                        onAdd = { /* Phase 3: open time picker */ },
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        FormField(
                            label = "START DATE",
                            value = formatDate(startDate),
                            onValueChange = {},
                            readOnly = true,
                            placeholder = "Apr 21, 2026",
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        FormField(
                            label = "END DATE",
                            value = formatDate(endDate),
                            onValueChange = {},
                            readOnly = true,
                            placeholder = "Apr 28, 2026",
                        )
                    }
                }
            }

            item {
                FormField(
                    label = "NOTES (OPTIONAL)",
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Take with food or milk\u2026",
                    singleLine = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
