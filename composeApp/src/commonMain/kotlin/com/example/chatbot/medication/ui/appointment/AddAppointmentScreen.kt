package com.example.chatbot.medication.ui.appointment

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
import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.domain.model.AppointmentType
import com.example.chatbot.medication.domain.validation.AppointmentValidationError
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection
import com.example.chatbot.medication.ui.format.formatDate
import com.example.chatbot.medication.ui.format.formatTime
import com.example.chatbot.medication.ui.format.todayDate
import com.example.chatbot.medication.ui.theme.MediAlarmColors
import kotlinx.datetime.LocalTime

/**
 * Input form for creating (or editing, if [prefill] is supplied) an
 * appointment.
 *
 * Parallels [com.example.chatbot.medication.ui.add.AddAlarmScreen]:
 *  - local `remember` state owns the user's edits,
 *  - the VM only takes over at Save and for validation banners,
 *  - entering with a [prefill] surfaces an `AppointmentAiBanner` and
 *    renames the header to "Review & Save" so the user knows they're
 *    reviewing AI output rather than typing cold.
 *
 * Date and time pickers are placeholders (read-only fields) — the
 * medication form has the same limitation in v1; swapping in a real
 * picker is a mechanical follow-up.
 */
@Composable
fun AddAppointmentScreen(
    viewModel: AddAppointmentViewModel,
    prefill: AppointmentPrefill?,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState) {
        if (uiState is AddAppointmentUiState.Saved) onSaved()
    }

    val today = remember { todayDate() }

    var type by remember { mutableStateOf(prefill?.type ?: AppointmentType.DOCTOR) }
    var title by remember { mutableStateOf(prefill?.title ?: "") }
    var date by remember { mutableStateOf(prefill?.date ?: today) }
    var time by remember { mutableStateOf(prefill?.time ?: LocalTime(9, 0)) }
    var location by remember { mutableStateOf(prefill?.location ?: "") }
    var provider by remember { mutableStateOf(prefill?.provider ?: "") }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }
    var reminder by remember { mutableStateOf(prefill?.reminderMinutesBefore ?: 30) }

    val isSaving = uiState is AddAppointmentUiState.Saving
    val validationErrors = (uiState as? AddAppointmentUiState.ValidationError)?.errors.orEmpty()
    val genericError = (uiState as? AddAppointmentUiState.Error)?.message

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Button(
                    onClick = {
                        viewModel.save(
                            type = type,
                            title = title,
                            date = date,
                            time = time,
                            location = location,
                            provider = provider,
                            notes = notes,
                            reminderMinutesBefore = reminder,
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MediAlarmColors.AppointmentBlue,
                        disabledContainerColor = MediAlarmColors.AppointmentBlue.copy(alpha = 0.6f),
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
                            text = "Save Appointment",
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
                    title = if (prefill != null) "Review & Save" else "New Appointment",
                    onBack = onBack,
                )
            }

            if (prefill != null) {
                item { AppointmentAiBanner(originalText = prefill.originalText) }
            }

            if (validationErrors.isNotEmpty()) {
                item { AppointmentValidationBanner(errors = validationErrors) }
            }

            if (genericError != null) {
                item { AppointmentErrorBanner(message = genericError) }
            }

            item {
                FormSection(label = "APPOINTMENT TYPE") {
                    AppointmentTypeSelector(
                        selected = type,
                        onSelect = { picked ->
                            type = picked
                            viewModel.clearError()
                        },
                    )
                }
            }

            item {
                FormField(
                    label = "TITLE",
                    value = title,
                    onValueChange = {
                        title = it
                        viewModel.clearError()
                    },
                    placeholder = "e.g. Annual Checkup",
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        FormField(
                            label = "DATE",
                            value = formatDate(date),
                            onValueChange = {},
                            readOnly = true,
                            placeholder = "Apr 22, 2026",
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        FormField(
                            label = "TIME",
                            value = formatTime(time),
                            onValueChange = {},
                            readOnly = true,
                            placeholder = "2:30 PM",
                        )
                    }
                }
            }

            item {
                FormField(
                    label = "LOCATION",
                    value = location,
                    onValueChange = { location = it },
                    placeholder = "Clinic name or address",
                )
            }

            item {
                FormField(
                    label = "DOCTOR / PROVIDER (OPTIONAL)",
                    value = provider,
                    onValueChange = { provider = it },
                    placeholder = "Dr. name\u2026",
                )
            }

            item {
                FormSection(label = "REMIND ME BEFORE") {
                    ReminderPicker(
                        selected = reminder,
                        onSelect = {
                            reminder = it
                            viewModel.clearError()
                        },
                    )
                }
            }

            item {
                FormField(
                    label = "NOTES (OPTIONAL)",
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Bring insurance card\u2026",
                    singleLine = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun AppointmentValidationBanner(errors: List<AppointmentValidationError>) {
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
private fun AppointmentErrorBanner(message: String) {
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
