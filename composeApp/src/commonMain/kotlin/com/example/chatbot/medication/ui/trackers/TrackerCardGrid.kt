package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.model.trackers.TrackerKind

/**
 * Count of today's log entries per tracker kind. Feeds the badges on
 * [TrackerCardGrid] so the user can tell at a glance whether a given
 * tracker has any activity today without scrolling to the feed.
 *
 * All fields default to `0` so an empty-state grid ("no logs yet")
 * renders without the tab needing a separate placeholder map.
 */
data class TrackerCounts(
    val pain: Int = 0,
    val stiffness: Int = 0,
    val activity: Int = 0,
    val sleep: Int = 0,
) {
    fun countOf(kind: TrackerKind): Int = when (kind) {
        TrackerKind.PAIN -> pain
        TrackerKind.STIFFNESS -> stiffness
        TrackerKind.ACTIVITY -> activity
        TrackerKind.SLEEP -> sleep
    }
}

/**
 * 2×2 grid of tracker-kind launcher cards. The top of the Trackers
 * tab.
 *
 * Row layout (two [Row]s of two cards each) rather than `LazyGrid`
 * because the tab's outer scroll is a [androidx.compose.foundation.lazy.LazyColumn]
 * and nesting a lazy grid inside another lazy container forces
 * explicit measurement constraints for no rendering win at four
 * items.
 *
 * Each card displays:
 *  - kind emoji + name (colour-keyed via [TrackerTheme]),
 *  - a subtitle that changes with count: `"Tap to log"` when empty,
 *    `"3 logs today"` when not,
 *  - a count badge in the upper-right when the count is non-zero,
 *    so a busy tab surfaces which kinds the user has been tracking
 *    most actively.
 */
@Composable
fun TrackerCardGrid(
    counts: TrackerCounts,
    onSelect: (TrackerKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TrackerCard(
                kind = TrackerKind.PAIN,
                count = counts.pain,
                onClick = { onSelect(TrackerKind.PAIN) },
                modifier = Modifier.weight(1f),
            )
            TrackerCard(
                kind = TrackerKind.STIFFNESS,
                count = counts.stiffness,
                onClick = { onSelect(TrackerKind.STIFFNESS) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TrackerCard(
                kind = TrackerKind.ACTIVITY,
                count = counts.activity,
                onClick = { onSelect(TrackerKind.ACTIVITY) },
                modifier = Modifier.weight(1f),
            )
            TrackerCard(
                kind = TrackerKind.SLEEP,
                count = counts.sleep,
                onClick = { onSelect(TrackerKind.SLEEP) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TrackerCard(
    kind: TrackerKind,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = themeFor(kind)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(theme.pale)
            .border(1.dp, theme.accent.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        if (count > 0) {
            CountBadge(
                count = count,
                accent = theme.accent,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
        Column {
            Text(theme.emoji, fontSize = 26.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = theme.label,
                style = MaterialTheme.typography.labelLarge,
                color = theme.accent,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitleFor(count),
                style = MaterialTheme.typography.labelSmall,
                color = theme.accent.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun CountBadge(count: Int, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun subtitleFor(count: Int): String = when (count) {
    0 -> "Tap to log"
    1 -> "1 log today"
    else -> "$count logs today"
}
