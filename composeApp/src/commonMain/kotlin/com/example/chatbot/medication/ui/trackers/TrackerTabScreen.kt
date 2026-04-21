package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.model.trackers.TrackerEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.ui.components.MediAlarmBottomNav
import com.example.chatbot.medication.ui.home.AiInputBar
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Trackers tab — four launcher cards on top, today's unified log
 * below, AI input bar at the bottom.
 *
 * ### Callback set
 *
 * The tab doesn't know about the [com.example.chatbot.medication.ui.navigation.Screen]
 * type. Instead it takes two typed callbacks:
 *  - [onStartLog] fires when the user taps a grid card → navigate to
 *    the matching `LogXxx` screen with no prefill,
 *  - [onEditEntry] fires when the user taps an existing log row →
 *    navigate to the same screen with a prefill carrying the
 *    entry's fields + `editingId`.
 * That split keeps the nav dispatch in [com.example.chatbot.medication.ui.navigation.MediAlarmNavGraph]
 * and leaves this composable screen-free.
 *
 * No explicit "is empty" state — the grid is always meaningful and
 * the log-list section shows a soft prompt when there are no entries
 * for today.
 */
@Composable
fun TrackerTabScreen(
    viewModel: TrackerTabViewModel,
    onStartLog: (TrackerKind) -> Unit,
    onEditEntry: (TrackerEntry) -> Unit,
    onAddViaAi: () -> Unit,
    onBottomNav: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            MediAlarmBottomNav(selectedRoute = "trackers", onNavigate = onBottomNav)
        },
    ) { padding ->
        when (val state = uiState) {
            TrackerTabUiState.Loading -> LoadingState(padding = padding, modifier = modifier)
            is TrackerTabUiState.Loaded -> TrackerContent(
                entries = state.entries,
                counts = state.counts,
                onStartLog = onStartLog,
                onEditEntry = onEditEntry,
                onAddViaAi = onAddViaAi,
                contentPadding = padding,
                modifier = modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LoadingState(padding: PaddingValues, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun TrackerContent(
    entries: List<TrackerEntry>,
    counts: TrackerCounts,
    onStartLog: (TrackerKind) -> Unit,
    onEditEntry: (TrackerEntry) -> Unit,
    onAddViaAi: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .padding(contentPadding)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            TrackerHeader(modifier = Modifier.padding(top = 16.dp, bottom = 20.dp))
        }

        item {
            TrackerCardGrid(counts = counts, onSelect = onStartLog)
            Spacer(Modifier.height(24.dp))
        }

        item {
            LogSectionHeader(entryCount = entries.size)
            Spacer(Modifier.height(8.dp))
        }

        if (entries.isEmpty()) {
            item { EmptyLogPrompt() }
        } else {
            itemsIndexed(
                items = entries,
                key = { _, entry -> "${entry.kind.name}-${entry.id}" },
            ) { index, entry ->
                LogRow(entry = entry, onClick = { onEditEntry(entry) })
                if (index < entries.lastIndex) {
                    HorizontalDivider(
                        color = MediAlarmColors.Border,
                        thickness = 0.5.dp,
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            AiInputBar(
                placeholder = "\u201CSharp knee pain 6/10, ran 5km\u2026\u201D",
                onClick = onAddViaAi,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun LogRow(entry: TrackerEntry, onClick: () -> Unit) {
    when (entry) {
        is TrackerEntry.Pain -> PainLogItem(entry = entry.entry, onClick = onClick)
        is TrackerEntry.Stiffness -> StiffnessLogItem(entry = entry.entry, onClick = onClick)
        is TrackerEntry.Activity -> ActivityLogItem(entry = entry.entry, onClick = onClick)
        is TrackerEntry.Sleep -> SleepLogItem(entry = entry.entry, onClick = onClick)
    }
}

@Composable
private fun TrackerHeader(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Today",
            style = MaterialTheme.typography.bodyMedium,
            color = MediAlarmColors.TextTertiary,
        )
        Text(
            text = buildAnnotatedString {
                append("Your ")
                withStyle(
                    SpanStyle(
                        color = MediAlarmColors.PainRed,
                        fontStyle = FontStyle.Italic,
                    ),
                ) { append("health") }
                append("\ntrackers")
            },
            style = MaterialTheme.typography.headlineLarge,
        )
    }
}

@Composable
private fun LogSectionHeader(entryCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Today\u2019s log",
            style = MaterialTheme.typography.headlineSmall,
        )
        if (entryCount > 0) {
            Text(
                text = "$entryCount ${if (entryCount == 1) "entry" else "entries"}",
                style = MaterialTheme.typography.labelMedium,
                color = MediAlarmColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun EmptyLogPrompt() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("\uD83D\uDCDD", fontSize = 36.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Nothing logged today",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Tap a tracker above or describe it in the bar below",
            style = MaterialTheme.typography.bodySmall,
            color = MediAlarmColors.TextTertiary,
            textAlign = TextAlign.Center,
        )
    }
}
