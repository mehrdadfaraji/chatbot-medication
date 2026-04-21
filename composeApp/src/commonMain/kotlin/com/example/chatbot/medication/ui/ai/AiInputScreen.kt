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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.collectAsState
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.components.BackHeader
import com.example.chatbot.medication.ui.components.TypingIndicator
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * "Add via AI" screen: chat transcript + a parsed-alarm preview card
 * that appears once the AI finishes parsing, with Confirm / Edit
 * actions.
 *
 * Phase 4 wires this through an [AiInputViewModel] that owns the
 * transcript + in-flight state. The screen is now a pure consumer of
 * [AiInputUiState] — it stringifies nothing, decides nothing about
 * which bubbles to show.
 *
 * The screen auto-scrolls to whichever item landed last: the typing
 * indicator during a request, the parsed card when one is available,
 * or the final AI message. The text field at the bottom is
 * persistent (not a tap-to-open launcher) — once you're on this
 * screen you want the keyboard immediately.
 */
@Composable
fun AiInputScreen(
    viewModel: AiInputViewModel,
    onConfirm: (MedicationAlarmPrefill) -> Unit,
    onEdit: (MedicationAlarmPrefill) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isLoading, uiState.parsedAlarm) {
        // Scroll to whatever lands last: typing indicator, parsed
        // card, or last message. Counting tail items keeps the index
        // right regardless of which optional rows are currently
        // visible.
        val tail = listOf(uiState.isLoading, uiState.parsedAlarm != null).count { it }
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
            items(
                items = uiState.messages,
                // Index-based key keeps scroll-position stable even
                // if two identical messages end up in the transcript
                // (e.g. user retries the same phrase).
                key = { message -> uiState.messages.indexOf(message).toString() + "_" + message.text.hashCode() },
            ) { message ->
                ChatBubble(message = message)
            }
            val parsed = uiState.parsedAlarm
            if (parsed != null) {
                item {
                    ParsedAlarmCard(
                        prefill = parsed,
                        onConfirm = { onConfirm(parsed) },
                        onEdit = { onEdit(parsed) },
                    )
                }
            }
            if (uiState.isLoading) {
                item { TypingIndicator() }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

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
                    text = "e.g. Ibuprofen 400mg twice daily for a week",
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
