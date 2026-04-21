package com.example.chatbot.medication.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.TypingIndicator
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * "Add via AI" screen: chat transcript + a parsed-item preview card
 * that appears once the AI finishes parsing, with Confirm / Edit
 * (reminders) or Save / Discard (trackers) actions.
 *
 * v3 handles six intents: medications and appointments (reminders,
 * routed to their form), plus pain / stiffness / activity / sleep
 * (trackers, saved straight to the repo via the VM). The screen
 * renders the matching card based on the sealed [ParsedResult] and
 * only ever shows one card at a time. Handling every intent through
 * one screen (rather than six) keeps the chat-style UX coherent —
 * the user doesn't know or care which classifier branch fired.
 */
@Composable
fun AiInputScreen(
    viewModel: AiInputViewModel,
    onConfirmMedication: (MedicationAlarmPrefill) -> Unit,
    onEditMedication: (MedicationAlarmPrefill) -> Unit,
    onConfirmAppointment: (AppointmentPrefill) -> Unit,
    onEditAppointment: (AppointmentPrefill) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isLoading, uiState.parsedResult) {
        // Scroll to whatever lands last: typing indicator, parsed
        // card, or last message. Counting tail items keeps the
        // index right regardless of which optional rows are
        // currently visible.
        val tail = listOf(uiState.isLoading, uiState.parsedResult != null).count { it }
        val lastIndex = uiState.messages.size + tail - 1
        if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                BackHeader(title = "Add via AI \u2728", onBack = onBack)
            }
        },
        bottomBar = {
            ChatInputBar(
                value = inputText,
                onValueChange = { inputText = it },
                onSend = {
                    val trimmed = inputText.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.send(trimmed)
                        inputText = ""
                    }
                },
                isLoading = uiState.isLoading,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = uiState.messages,
                // Positional index keeps the key unique when the user
                // retries the same phrase (two messages with identical
                // text would otherwise collide on `indexOf`-based keys).
                key = { index, message -> "$index-${message.text.hashCode()}" },
            ) { _, message ->
                ChatBubble(message = message)
            }
            when (val parsed = uiState.parsedResult) {
                is ParsedResult.Medication -> {
                    item { IntentBadge(kind = IntentKind.MEDICATION) }
                    item {
                        ParsedAlarmCard(
                            prefill = parsed.prefill,
                            onConfirm = { onConfirmMedication(parsed.prefill) },
                            onEdit = { onEditMedication(parsed.prefill) },
                        )
                    }
                }
                is ParsedResult.Appointment -> {
                    item { IntentBadge(kind = IntentKind.APPOINTMENT) }
                    item {
                        ParsedAppointmentCard(
                            prefill = parsed.prefill,
                            onConfirm = { onConfirmAppointment(parsed.prefill) },
                            onEdit = { onEditAppointment(parsed.prefill) },
                        )
                    }
                }
                is ParsedResult.Pain -> {
                    item { IntentBadge(kind = IntentKind.PAIN) }
                    item {
                        ParsedTrackerCard(
                            emoji = parsed.entry.type.emoji,
                            title = "Pain logged",
                            headerColor = MediAlarmColors.PainRed,
                            accentColor = MediAlarmColors.PainRed,
                            fields = listOf(
                                "LOCATION" to parsed.entry.location,
                                "TYPE" to parsed.entry.type.label,
                                "INTENSITY" to "${parsed.entry.intensity} / 10",
                            ) + noteRow(parsed.entry.notes),
                            onSave = { viewModel.saveTracker(parsed) },
                            onDiscard = { viewModel.clearParsed() },
                        )
                    }
                }
                is ParsedResult.Stiffness -> {
                    item { IntentBadge(kind = IntentKind.STIFFNESS) }
                    item {
                        ParsedTrackerCard(
                            emoji = parsed.entry.movementAbility.emoji,
                            title = "Stiffness logged",
                            headerColor = MediAlarmColors.StiffnessPurple,
                            accentColor = MediAlarmColors.StiffnessPurple,
                            fields = listOf(
                                "LOCATION" to parsed.entry.location,
                                "MOVEMENT" to parsed.entry.movementAbility.label,
                            ) + noteRow(parsed.entry.notes),
                            onSave = { viewModel.saveTracker(parsed) },
                            onDiscard = { viewModel.clearParsed() },
                        )
                    }
                }
                is ParsedResult.Activity -> {
                    item { IntentBadge(kind = IntentKind.ACTIVITY) }
                    item {
                        ParsedTrackerCard(
                            emoji = parsed.entry.kind.emoji,
                            title = "Activity logged",
                            headerColor = MediAlarmColors.ActivityBlue,
                            accentColor = MediAlarmColors.ActivityBlue,
                            fields = activityFields(parsed.entry)
                                + noteRow(parsed.entry.notes),
                            onSave = { viewModel.saveTracker(parsed) },
                            onDiscard = { viewModel.clearParsed() },
                        )
                    }
                }
                is ParsedResult.Sleep -> {
                    item { IntentBadge(kind = IntentKind.SLEEP) }
                    item {
                        ParsedTrackerCard(
                            emoji = parsed.entry.quality.emoji,
                            title = "Sleep logged",
                            headerColor = MediAlarmColors.SleepGreen,
                            accentColor = MediAlarmColors.SleepGreen,
                            fields = listOf(
                                "DURATION" to parsed.entry.duration.label,
                                "QUALITY" to parsed.entry.quality.label,
                            ) + noteRow(parsed.entry.notes),
                            onSave = { viewModel.saveTracker(parsed) },
                            onDiscard = { viewModel.clearParsed() },
                        )
                    }
                }
                null -> Unit
            }
            if (uiState.isLoading) {
                item { TypingIndicator() }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

/**
 * Tiny pill that surfaces which branch the classifier picked, so
 * the user can sanity-check "the AI thinks this is a X" before
 * they even read the card. Colour matches the card underneath.
 */
private enum class IntentKind { MEDICATION, APPOINTMENT, PAIN, STIFFNESS, ACTIVITY, SLEEP }

@Composable
private fun IntentBadge(kind: IntentKind) {
    val (label, bg, fg) = when (kind) {
        IntentKind.MEDICATION -> Triple(
            "\uD83D\uDC8A  Medication",
            MediAlarmColors.AccentPale,
            MaterialTheme.colorScheme.primary,
        )
        IntentKind.APPOINTMENT -> Triple(
            "\uD83D\uDCC5  Appointment",
            MediAlarmColors.AppointmentBluePale,
            MediAlarmColors.AppointmentBlue,
        )
        IntentKind.PAIN -> Triple(
            "\uD83D\uDD34  Pain",
            MediAlarmColors.PainPale,
            MediAlarmColors.PainRed,
        )
        IntentKind.STIFFNESS -> Triple(
            "\uD83D\uDFE3  Stiffness",
            MediAlarmColors.StiffnessPale,
            MediAlarmColors.StiffnessPurple,
        )
        IntentKind.ACTIVITY -> Triple(
            "\uD83C\uDFC3  Activity",
            MediAlarmColors.ActivityPale,
            MediAlarmColors.ActivityBlue,
        )
        IntentKind.SLEEP -> Triple(
            "\uD83D\uDE34  Sleep",
            MediAlarmColors.SleepPale,
            MediAlarmColors.SleepGreen,
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
        )
    }
}

/**
 * Activity cards hide the 0-valued distance/duration rows because
 * rendering "DISTANCE: 0 km" in a confirmation card undercuts the
 * "AI got this right" confidence signal — if the parser couldn't
 * infer a distance, we don't volunteer a zero.
 */
private fun activityFields(
    entry: com.example.chatbot.medication.domain.model.trackers.ActivityEntry,
): List<Pair<String, String>> = buildList {
    add("TYPE" to "${entry.kind.emoji}  ${entry.kind.label}")
    if (entry.distanceKm > 0.0) {
        add("DISTANCE" to "${entry.distanceKm} km")
    }
    if (entry.durationMinutes > 0) {
        add("DURATION" to "${entry.durationMinutes} min")
    }
    if (entry.sessions > 1) {
        add("SESSIONS" to entry.sessions.toString())
    }
}

/** "NOTES: …" row, conditionally appended when the entry has a non-blank note. */
private fun noteRow(notes: String): List<Pair<String, String>> =
    if (notes.isBlank()) emptyList() else listOf("NOTES" to notes)

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    text = "e.g. Ibuprofen 400mg twice daily, or Dentist Friday 2pm",
                    color = MediAlarmColors.TextTertiary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MediAlarmColors.Border,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = true,
            enabled = !isLoading,
        )
        val sendEnabled = value.isNotBlank() && !isLoading
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (sendEnabled) MaterialTheme.colorScheme.primary else MediAlarmColors.Surface2,
                )
                .clickable(enabled = sendEnabled, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "\u2192",
                color = if (sendEnabled) Color.White else MediAlarmColors.TextTertiary,
                fontSize = 18.sp,
            )
        }
    }
}
