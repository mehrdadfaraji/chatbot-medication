package com.example.chatbot.medication.ui.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.MedicationScheduler
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.domain.validation.ValidationError
import com.example.chatbot.medication.ui.components.AiBanner
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection
import com.example.chatbot.medication.ui.format.formatDate
import com.example.chatbot.medication.ui.format.plusDays
import com.example.chatbot.medication.ui.format.todayDate
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Input form for creating (or editing, if [prefill] is supplied) a
 * medication alarm.
 *
 * ### State ownership
 *
 * Form fields are still local `remember { mutableStateOf(...) }`
 * state — the composable continues to "own" the user's edits while
 * they're in flight. The [viewModel] only takes over at two seams:
 *  - the Save button's click delegates to [AddAlarmViewModel.save],
 *  - the composable observes [AddAlarmViewModel.uiState] so it can
 *    show a validation banner, show a spinner during persistence,
 *    and fire [onSaved] once the VM reports success.
 *
 * This split keeps the form's text-field recompositions out of the
 * VM (it would thrash the save button's click handler for no reason)
 * while still routing the one-way "save" signal through a single
 * coordinator.
 *
 * ### Phase-2 carry-overs
 *
 *  - The time picker / date picker dialogs are still TODO — `onAdd`
 *    on the time-chip row and the date fields remain read-only.
 *    Validation correctly flags "at least one time required" if the
 *    user picks `CUSTOM` and doesn't seed any times, so the form is
 *    still safe to save.
 */
@Composable
fun AddAlarmScreen(
    viewModel: AddAlarmViewModel,
    prefill: MedicationAlarmPrefill?,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    // One-way nav signal: when the VM reports Saved, pop back home.
    // Keyed on the state so we only fire once per transition.
    LaunchedEffect(uiState) {
        if (uiState is AddAlarmUiState.Saved) onSaved()
    }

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

    val isSaving = uiState is AddAlarmUiState.Saving
    val validationErrors = (uiState as? AddAlarmUiState.ValidationError)?.errors.orEmpty()
    val genericError = (uiState as? AddAlarmUiState.Error)?.message

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Button(
                    onClick = {
                        viewModel.save(
                            name = name,
                            dosage = dosage,
                            frequency = frequency,
                            times = times,
                            startDate = startDate,
                            endDate = endDate,
                            notes = notes,
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    ),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text(
                            text = "Save Medication Alarm",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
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

            if (validationErrors.isNotEmpty()) {
                item { ValidationErrorBanner(errors = validationErrors) }
            }

            if (genericError != null) {
                item { GenericErrorBanner(message = genericError) }
            }

            item {
                FormField(
                    label = "MEDICATION NAME",
                    value = name,
                    onValueChange = {
                        name = it
                        viewModel.clearError()
                    },
                    placeholder = "e.g. Amoxicillin",
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        FormField(
                            label = "DOSAGE",
                            value = dosage,
                            onValueChange = {
                                dosage = it
                                viewModel.clearError()
                            },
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
                            viewModel.clearError()
                        },
                    )
                }
            }

            item {
                FormSection(label = "ALARM TIMES") {
                    TimeChipRow(
                        times = times,
                        onRemove = { removed ->
                            times = times - removed
                            viewModel.clearError()
                        },
                        onAdd = { /* Time picker comes in a later phase. */ },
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

/**
 * Inline banner listing every [ValidationError] the VM reported.
 *
 * Per-field underlines would be a nicer UX but require threading an
 * `errorMessage` parameter through every [FormField] — a follow-up
 * polish pass. The banner renders all violations at once so the user
 * doesn't play whack-a-mole, which is what the validator's
 * "collect-all-errors" contract was designed for.
 */
@Composable
private fun ValidationErrorBanner(errors: List<ValidationError>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MediAlarmColors.AccentPale)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "\u26A0\uFE0F", fontSize = 16.sp)
            Spacer(Modifier.size(8.dp))
            Text(
                text = "Please fix the following:",
                style = MaterialTheme.typography.labelLarge,
                color = MediAlarmColors.Accent,
            )
        }
        errors.forEach { err ->
            Text(
                text = "\u2022 ${err.message}",
                style = MaterialTheme.typography.bodySmall,
                color = MediAlarmColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun GenericErrorBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MediAlarmColors.AccentPale)
            .padding(14.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MediAlarmColors.Accent,
        )
    }
}
