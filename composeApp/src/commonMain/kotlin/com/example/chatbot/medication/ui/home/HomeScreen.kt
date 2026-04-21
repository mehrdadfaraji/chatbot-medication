package com.example.chatbot.medication.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.ui.components.MediAlarmBottomNav
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Today's view — the app's root screen.
 *
 * Reads its state from a [HomeViewModel] and dispatches on
 * [HomeUiState]:
 *  - `Loading` → centered spinner while the repo subscription warms
 *    up (usually instant for the in-memory impl).
 *  - `Empty`   → friendly zero-state with "Add via AI" /
 *    "Add manually" CTAs.
 *  - `Success` → the full summary + timeline experience.
 *  - `Error`   → defensive text block (unreachable today; the
 *    in-memory repo never errors).
 *
 * The stateful composable is deliberately thin — rendering logic
 * lives in [HomeContent] / [EmptyHomeState] so those composables stay
 * usable in previews and snapshot tests without instantiating a VM.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onAddViaAi: () -> Unit,
    onAddManually: () -> Unit,
    onSeeAllSchedule: () -> Unit,
    onOpenSettings: () -> Unit,
    onBottomNav: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    HomeScreenScaffold(
        uiState = uiState,
        onAddViaAi = onAddViaAi,
        onAddManually = onAddManually,
        onSeeAllSchedule = onSeeAllSchedule,
        onOpenSettings = onOpenSettings,
        onBottomNav = onBottomNav,
        onMarkTaken = viewModel::markAsTaken,
        modifier = modifier,
    )
}

@Composable
private fun HomeScreenScaffold(
    uiState: HomeUiState,
    onAddViaAi: () -> Unit,
    onAddManually: () -> Unit,
    onSeeAllSchedule: () -> Unit,
    onOpenSettings: () -> Unit,
    onBottomNav: (String) -> Unit,
    onMarkTaken: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            MediAlarmBottomNav(
                selectedRoute = "home",
                onNavigate = onBottomNav,
            )
        },
    ) { padding ->
        when (uiState) {
            HomeUiState.Loading -> LoadingState(padding = padding, modifier = modifier)
            HomeUiState.Empty -> EmptyHomeState(
                padding = padding,
                onAddViaAi = onAddViaAi,
                onAddManually = onAddManually,
                modifier = modifier,
            )
            is HomeUiState.Success -> HomeContent(
                summaryData = uiState.summary,
                scheduleItems = uiState.scheduleItems,
                onAddViaAi = onAddViaAi,
                onSeeAll = onSeeAllSchedule,
                onOpenSettings = onOpenSettings,
                onMarkTaken = onMarkTaken,
                contentPadding = padding,
                modifier = modifier.fillMaxSize(),
            )
            is HomeUiState.Error -> ErrorState(
                message = uiState.message,
                padding = padding,
                modifier = modifier,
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
private fun ErrorState(message: String, padding: PaddingValues, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyHomeState(
    padding: PaddingValues,
    onAddViaAi: () -> Unit,
    onAddManually: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "\uD83D\uDCC5", fontSize = 48.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Nothing scheduled today",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Add a medication alarm or an appointment — describe it in plain words, or fill in the form.",
            style = MaterialTheme.typography.bodyMedium,
            color = MediAlarmColors.TextTertiary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onAddViaAi,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(
                text = "\u2728  Add via AI",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAddManually,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(30.dp),
            border = BorderStroke(1.dp, MediAlarmColors.Border),
        ) {
            Text(
                text = "Add manually",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun HomeContent(
    summaryData: SummaryUiModel,
    scheduleItems: List<ScheduleItem>,
    onAddViaAi: () -> Unit,
    onSeeAll: () -> Unit,
    onOpenSettings: () -> Unit,
    onMarkTaken: (String) -> Unit,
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
            HomeHeader(
                onOpenSettings = onOpenSettings,
                modifier = Modifier.padding(top = 16.dp, bottom = 20.dp),
            )
        }

        item {
            SummaryCard(
                takenCount = summaryData.takenCount,
                totalCount = summaryData.totalCount,
                nextDoseTime = summaryData.nextDoseTime,
                remainingCount = summaryData.remainingCount,
                appointmentCount = summaryData.appointmentCount,
            )
            Spacer(Modifier.height(24.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Schedule",
                    style = MaterialTheme.typography.headlineSmall,
                )
                TextButton(onClick = onSeeAll) {
                    Text(
                        text = "See all",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        itemsIndexed(
            items = scheduleItems,
            key = { _, item -> item.id },
        ) { index, item ->
            val bottomPad = if (index < scheduleItems.lastIndex) 12.dp else 0.dp
            when (item) {
                is ScheduleItem.MedicationItem -> MedicationTimelineItem(
                    item = item,
                    onClick = { onMarkTaken(item.id) },
                    modifier = Modifier.padding(bottom = bottomPad),
                )
                is ScheduleItem.AppointmentItem -> AppointmentTimelineItem(
                    item = item,
                    onClick = null,
                    modifier = Modifier.padding(bottom = bottomPad),
                )
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            AiInputBar(
                placeholder = "\u201CAdd Ibuprofen 400mg twice daily\u2026\u201D",
                onClick = onAddViaAi,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun HomeHeader(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column {
            Text(
                text = "Good morning,",
                style = MaterialTheme.typography.bodyMedium,
                color = MediAlarmColors.TextTertiary,
            )
            Text(
                text = buildAnnotatedString {
                    append("Your ")
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            fontStyle = FontStyle.Italic,
                        ),
                    ) { append("schedule") }
                    append("\nfor today")
                },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        // Settings gear — took over from the bottom-nav Settings
        // slot when trackers moved in. Kept visually quiet (pale
        // surface, no shadow) so it doesn't compete with the AI
        // input bar for the primary CTA.
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MediAlarmColors.PrimaryPale)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Text("\u2699\uFE0F", fontSize = 18.sp)
        }
    }
}
