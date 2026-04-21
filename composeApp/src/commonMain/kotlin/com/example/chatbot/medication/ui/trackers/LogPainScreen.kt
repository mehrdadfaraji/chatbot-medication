package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.chatbot.medication.domain.model.trackers.PainPrefill
import com.example.chatbot.medication.domain.model.trackers.PainType
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection
import com.example.chatbot.medication.ui.theme.MediAlarmColors
/**
 * Log pain form — location preset chips + pain type chips +
 * 1–10 intensity slider + optional notes.
 *
 * See [com.example.chatbot.medication.ui.navigation.Screen.LogPain]
 * for the prefill contract: non-null `editingId` flips this into
 * edit mode (update instead of add, Delete button, "Edit" title).
 *
 * Field state uses `remember { mutableStateOf(...) }` rather than a
 * VM-owned reactive form, matching `AddAppointmentScreen` — the VM
 * only takes over at Save. That keeps input responsive even during
 * a background write and means rotation / recomposition can't
 * drop a half-typed notes field.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogPainScreen(
    viewModel: LogPainViewModel,
    prefill: PainPrefill?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState) {
        if (uiState is LogEntryUiState.Done) onDone()
    }

    val theme = remember { themeFor(com.example.chatbot.medication.domain.model.trackers.TrackerKind.PAIN) }
    val isEditMode = prefill?.editingId != null
    val isBusy = uiState is LogEntryUiState.Saving || uiState is LogEntryUiState.Deleting
    val errorMessage = (uiState as? LogEntryUiState.Error)?.message

    var location by remember { mutableStateOf(prefill?.location ?: "") }
    var painType by remember { mutableStateOf(prefill?.type ?: PainType.SHARP) }
    var intensity by remember { mutableStateOf(prefill?.intensity ?: 5) }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }

    val locationPresets = remember {
        listOf("Head", "Neck", "Shoulders", "Lower back", "Knees", "Chest", "Abdomen", "Hips")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            LogFormBottomBar(
                isEditMode = isEditMode,
                isBusy = isBusy,
                saveLabel = if (isEditMode) "Update Pain Log" else "Save Pain Log",
                accent = theme.accent,
                onSave = {
                    viewModel.submit(
                        editingId = prefill?.editingId,
                        location = location,
                        type = painType,
                        intensity = intensity,
                        notes = notes,
                    )
                },
                onDelete = { prefill?.editingId?.let { viewModel.delete(it) } },
            )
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
                    title = if (isEditMode) "Edit pain log" else "Log pain \uD83D\uDD34",
                    onBack = onBack,
                )
            }

            if (!prefill?.originalText.isNullOrBlank()) {
                item {
                    TrackerAiBanner(
                        originalText = prefill.originalText,
                        accent = theme.accent,
                        pale = theme.pale,
                    )
                }
            }

            if (errorMessage != null) {
                item { LogFormErrorBanner(message = errorMessage) }
            }

            item {
                FormSection(label = "PAIN LOCATION") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        locationPresets.forEach { preset ->
                            SelectableChip(
                                label = preset,
                                isSelected = location == preset,
                                accent = theme.accent,
                                pale = theme.pale,
                                onSelect = { location = preset },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FormField(
                        label = "",
                        value = if (location in locationPresets) "" else location,
                        onValueChange = { location = it },
                        placeholder = "Or type a custom location\u2026",
                    )
                }
            }

            item {
                FormSection(label = "PAIN TYPE") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PainType.entries.forEach { type ->
                            SelectableChip(
                                label = "${type.emoji} ${type.label}",
                                isSelected = painType == type,
                                accent = theme.accent,
                                pale = theme.pale,
                                onSelect = { painType = type },
                            )
                        }
                    }
                }
            }

            item {
                FormSection(label = "PAIN INTENSITY \u2014 $intensity/10") {
                    IntensitySlider(
                        value = intensity,
                        onChange = { intensity = it },
                        accent = theme.accent,
                    )
                }
            }

            item {
                FormField(
                    label = "NOTES (OPTIONAL)",
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Started after sitting for 2 hours\u2026",
                    singleLine = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
