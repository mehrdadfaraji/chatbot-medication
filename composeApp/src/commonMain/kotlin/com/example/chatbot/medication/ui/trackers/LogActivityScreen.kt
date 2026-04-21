package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.chatbot.medication.domain.model.trackers.ActivityKind
import com.example.chatbot.medication.domain.model.trackers.ActivityPrefill
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.FormField
import com.example.chatbot.medication.ui.components.FormSection

/**
 * Log activity form — activity-kind chips + distance + duration +
 * sessions + optional notes.
 *
 * Distance and duration are free-text with numeric keyboards (not
 * sliders) because run/walk data is self-reported from fitness
 * trackers — users almost always copy a number they already know,
 * and pinning a slider to 5.24 km is painful. Empty fields are
 * accepted (defaulting to 0) so logging a 30-minute walk without
 * a distance tracker is a two-tap + type flow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogActivityScreen(
    viewModel: LogActivityViewModel,
    prefill: ActivityPrefill?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState) {
        if (uiState is LogEntryUiState.Done) onDone()
    }

    val theme = remember { themeFor(TrackerKind.ACTIVITY) }
    val isEditMode = prefill?.editingId != null
    val isBusy = uiState is LogEntryUiState.Saving || uiState is LogEntryUiState.Deleting
    val errorMessage = (uiState as? LogEntryUiState.Error)?.message

    var kind by remember { mutableStateOf(prefill?.kind ?: ActivityKind.WALK) }
    var distanceText by remember {
        mutableStateOf(
            prefill?.distanceKm?.takeIf { it > 0.0 }?.let { formatDecimal(it) } ?: "",
        )
    }
    var durationText by remember {
        mutableStateOf(prefill?.durationMinutes?.takeIf { it > 0 }?.toString() ?: "")
    }
    var sessionsText by remember {
        mutableStateOf(prefill?.sessions?.coerceAtLeast(1)?.toString() ?: "1")
    }
    var notes by remember { mutableStateOf(prefill?.notes ?: "") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            LogFormBottomBar(
                isEditMode = isEditMode,
                isBusy = isBusy,
                saveLabel = if (isEditMode) "Update Activity Log" else "Save Activity Log",
                accent = theme.accent,
                onSave = {
                    viewModel.submit(
                        editingId = prefill?.editingId,
                        kind = kind,
                        distanceKm = distanceText.toDoubleOrNull() ?: 0.0,
                        durationMinutes = durationText.toIntOrNull() ?: 0,
                        sessions = sessionsText.toIntOrNull() ?: 1,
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
                    title = if (isEditMode) "Edit activity log" else "Log activity \uD83D\uDD35",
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
                FormSection(label = "ACTIVITY TYPE") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ActivityKind.entries.forEach { k ->
                            SelectableChip(
                                label = "${k.emoji} ${k.label}",
                                isSelected = kind == k,
                                accent = theme.accent,
                                pale = theme.pale,
                                onSelect = { kind = k },
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        FormField(
                            label = "DISTANCE (KM)",
                            value = distanceText,
                            onValueChange = { distanceText = it },
                            placeholder = "5.2",
                            keyboardType = KeyboardType.Decimal,
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        FormField(
                            label = "DURATION (MIN)",
                            value = durationText,
                            onValueChange = { durationText = it },
                            placeholder = "28",
                            keyboardType = KeyboardType.Number,
                        )
                    }
                }
            }

            item {
                FormField(
                    label = "SESSIONS",
                    value = sessionsText,
                    onValueChange = { sessionsText = it },
                    placeholder = "1",
                    keyboardType = KeyboardType.Number,
                )
            }

            item {
                FormField(
                    label = "NOTES (OPTIONAL)",
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Morning run along the river\u2026",
                    singleLine = false,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

/**
 * One-decimal render for prefill distances. Mirrors
 * [TrackerLogItems]' `formatDistance` so `5.0` round-trips as `"5"`
 * instead of `"5.0"` on re-entry to an edit screen, which would
 * confuse the user into thinking the number changed.
 */
private fun formatDecimal(km: Double): String {
    val rounded = ((km * 10.0).toInt()).coerceAtLeast(0)
    val whole = rounded / 10
    val frac = rounded % 10
    return if (frac == 0) whole.toString() else "$whole.$frac"
}
