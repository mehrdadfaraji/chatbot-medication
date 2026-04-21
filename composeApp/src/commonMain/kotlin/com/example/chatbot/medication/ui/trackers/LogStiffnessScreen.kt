package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.model.trackers.MovementAbility
import com.example.chatbot.medication.domain.model.trackers.StiffnessPrefill
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Log stiffness form — location preset chips + movement-ability
 * radio stack + optional notes.
 *
 * Movement ability is a three-row stacked selector (not chips)
 * because each option deserves its own line: the labels are long,
 * the semantic distance between "No movement" and "Moderate
 * movement" is worth calling out with vertical rhythm, and a
 * stacked list mirrors Material's radio convention.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogStiffnessScreen(
    viewModel: LogStiffnessViewModel,
    prefill: StiffnessPrefill?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState) {
        if (uiState is LogEntryUiState.Done) onDone()
    }

    val theme = remember { themeFor(TrackerKind.STIFFNESS) }
    val isEditMode = prefill?.editingId != null
    val isBusy = uiState is LogEntryUiState.Saving || uiState is LogEntryUiState.Deleting
    val errorMessage = (uiState as? LogEntryUiState.Error)?.message

    var location by remember { mutableStateOf(prefill?.location ?: "") }
    var movementAbility by remember { mutableStateOf(prefill?.movementAbility ?: MovementAbility.MODERATE_MOVEMENT) }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }

    val locationPresets = remember {
        listOf("Knees", "Lower back", "Neck", "Hips", "Shoulders", "Fingers", "Ankles")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            LogFormBottomBar(
                isEditMode = isEditMode,
                isBusy = isBusy,
                saveLabel = if (isEditMode) "Update Stiffness Log" else "Save Stiffness Log",
                accent = theme.accent,
                onSave = {
                    viewModel.submit(
                        editingId = prefill?.editingId,
                        location = location,
                        movementAbility = movementAbility,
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
                    title = if (isEditMode) "Edit stiffness log" else "Log stiffness \uD83D\uDFE3",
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
                FormSection(label = "WHERE DO YOU FEEL STIFFNESS?") {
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
                FormSection(label = "MOVEMENT ABILITY") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MovementAbility.entries.forEach { ability ->
                            MovementAbilityRow(
                                ability = ability,
                                isSelected = movementAbility == ability,
                                accent = theme.accent,
                                pale = theme.pale,
                                onSelect = { movementAbility = ability },
                            )
                        }
                    }
                }
            }

            item {
                FormField(
                    label = "NOTES (OPTIONAL)",
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Worse in the morning\u2026",
                    singleLine = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun MovementAbilityRow(
    ability: MovementAbility,
    isSelected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    pale: androidx.compose.ui.graphics.Color,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accent else MediAlarmColors.Border,
                shape = RoundedCornerShape(12.dp),
            )
            .background(if (isSelected) pale else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onSelect)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(ability.emoji, fontSize = 18.sp)
        Text(
            text = ability.label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}
