package com.example.chatbot.medication.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.ui.components.MediAlarmBottomNav
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Today's view — the app's root screen.
 *
 * Everything above the fold in the mockup: warm greeting, summary card,
 * scrollable timeline, AI input bar, bottom nav. Completely static for
 * Phase 2 — all data comes in as parameters and all interactions are
 * lambdas. Phase 3 will put a ViewModel upstream that produces the
 * [summaryData] / [timelineItems] flows.
 */
@Composable
fun HomeScreen(
    summaryData: SummaryUiModel,
    timelineItems: List<TimelineItemUiModel>,
    onAddViaAi: () -> Unit,
    onAddManually: () -> Unit,
    onBottomNav: (String) -> Unit,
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
        HomeContent(
            summaryData = summaryData,
            timelineItems = timelineItems,
            onAddViaAi = onAddViaAi,
            onSeeAll = onAddManually,
            contentPadding = padding,
            modifier = modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun HomeContent(
    summaryData: SummaryUiModel,
    timelineItems: List<TimelineItemUiModel>,
    onAddViaAi: () -> Unit,
    onSeeAll: () -> Unit,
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
            HomeHeader(modifier = Modifier.padding(top = 16.dp, bottom = 20.dp))
        }

        item {
            SummaryCard(
                takenCount = summaryData.takenCount,
                totalCount = summaryData.totalCount,
                nextDoseTime = summaryData.nextDoseTime,
                remainingCount = summaryData.remainingCount,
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
            items = timelineItems,
            key = { _, item -> item.id },
        ) { index, item ->
            MedicationTimelineItem(
                item = item,
                modifier = Modifier.padding(
                    bottom = if (index < timelineItems.lastIndex) 12.dp else 0.dp,
                ),
            )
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
private fun HomeHeader(modifier: Modifier = Modifier) {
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
                    ) { append("medications") }
                    append("\nfor today")
                },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MediAlarmColors.PrimaryPale),
            contentAlignment = Alignment.Center,
        ) {
            Text("\uD83D\uDC64", fontSize = 18.sp)
        }
    }
}
