package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.model.trackers.SleepDuration
import com.example.chatbot.medication.domain.model.trackers.SleepPrefill
import com.example.chatbot.medication.domain.model.trackers.SleepQuality
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Log sleep form — duration bucket chips + emoji quality selector +
 * optional notes.
 *
 * Quality uses a dedicated emoji row (not plain chips) because the
 * five options correspond to a faces-scale that's more scannable
 * when the glyphs are the primary affordance; tiny text labels sit
 * beneath each tile for accessibility readers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogSleepScreen(
    viewModel: LogSleepViewModel,
    prefill: SleepPrefill?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState) {
        if (uiState is LogEntryUiState.Done) onDone()
    }

    val theme = remember { themeFor(TrackerKind.SLEEP) }
    val isEditMode = prefill?.editingId != null
    val isBusy = uiState is LogEntryUiState.Saving || uiState is LogEntryUiState.Deleting
    val errorMessage = (uiState as? LogEntryUiState.Error)?.message

    var duration by remember { mutableStateOf(prefill?.duration ?: SleepDuration.SEVEN_TO_EIGHT) }
    var quality by remember { mutableStateOf(prefill?.quality ?: SleepQuality.OK) }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            LogFormBottomBar(
                isEditMode = isEditMode,
                isBusy = isBusy,
                saveLabel = if (isEditMode) "Update Sleep Log" else "Save Sleep Log",
                accent = theme.accent,
                onSave = {
                    viewModel.submit(
                        editingId = prefill?.editingId,
                        duration = duration,
                        quality = quality,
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
                    title = if (isEditMode) "Edit sleep log" else "Log sleep \uD83D\uDFE2",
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
                FormSection(label = "SLEEP DURATION") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SleepDuration.entries.forEach { d ->
                            SelectableChip(
                                label = d.label,
                                isSelected = duration == d,
                                accent = theme.accent,
                                pale = theme.pale,
                                onSelect = { duration = d },
                            )
                        }
                    }
                }
            }

            item {
                FormSection(label = "SLEEP QUALITY") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        SleepQuality.entries.forEach { q ->
                            QualityTile(
                                quality = q,
                                isSelected = quality == q,
                                accent = theme.accent,
                                pale = theme.pale,
                                onSelect = { quality = q },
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
                    placeholder = "Woke up twice, vivid dreams\u2026",
                    singleLine = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun QualityTile(
    quality: SleepQuality,
    isSelected: Boolean,
    accent: Color,
    pale: Color,
    onSelect: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onSelect),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) accent else MediAlarmColors.Border,
                    shape = RoundedCornerShape(14.dp),
                )
                .background(if (isSelected) pale else MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(quality.emoji, fontSize = 22.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = quality.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) accent else MediAlarmColors.TextTertiary,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}
