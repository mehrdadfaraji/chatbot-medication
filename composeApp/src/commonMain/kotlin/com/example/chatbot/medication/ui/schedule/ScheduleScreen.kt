package com.example.chatbot.medication.ui.schedule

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.ui.components.MediAlarmBottomNav
import com.example.chatbot.medication.ui.home.AppointmentTimelineItem
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Full-history view of the user's appointments, grouped by date.
 *
 * Entry points: the `Schedule` tab in the bottom nav **and** the
 * "See all" link on the Home header. This is the companion to the
 * today-only Home timeline — it's where the user goes to confirm
 * "did my Friday appointment actually save?" or "when is my next
 * visit?". Past, today, and future dates are all rendered so the
 * screen doubles as a lightweight visit log.
 *
 * Rendering is deliberately thin: the VM hands over
 * pre-formatted [ScheduleGroup]s and we reuse the
 * [AppointmentTimelineItem] composable from the home feed, so the
 * card chrome (type chip, colour, status badge) stays in lockstep
 * between the two surfaces.
 */
@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    onBack: () -> Unit,
    onBottomNav: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            MediAlarmBottomNav(
                selectedRoute = "schedule",
                onNavigate = onBottomNav,
            )
        },
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ScheduleTopBar(onBack = onBack)
            when (val state = uiState) {
                ScheduleUiState.Loading -> LoadingState()
                ScheduleUiState.Empty -> EmptyState()
                is ScheduleUiState.Success -> ScheduleList(groups = state.groups)
            }
        }
    }
}

@Composable
private fun ScheduleTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Text(text = "\u2190", fontSize = 22.sp)
        }
        Spacer(Modifier.size(4.dp))
        Text(
            text = "Schedule",
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "\uD83D\uDCC5", fontSize = 44.sp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "No appointments yet",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Add an appointment from the home screen — via AI or the manual form — and it will show up here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MediAlarmColors.TextTertiary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ScheduleList(groups: List<ScheduleGroup>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        groups.forEachIndexed { groupIndex, group ->
            item(key = "header-${group.date}") {
                if (groupIndex > 0) Spacer(Modifier.height(20.dp))
                ScheduleGroupHeader(group = group)
                Spacer(Modifier.height(10.dp))
            }
            items(
                items = group.items,
                key = { "row-${it.id}" },
            ) { item ->
                val isLast = item === group.items.last()
                val bottomPad = if (!isLast) 10.dp else 0.dp
                AppointmentTimelineItem(
                    item = item,
                    onClick = null,
                    modifier = Modifier.padding(bottom = bottomPad),
                )
            }
        }
    }
}

@Composable
private fun ScheduleGroupHeader(group: ScheduleGroup) {
    Column {
        Text(
            text = group.headerLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        val secondary = group.secondaryLabel
        if (secondary != null) {
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelMedium,
                color = MediAlarmColors.TextTertiary,
            )
        }
    }
}
