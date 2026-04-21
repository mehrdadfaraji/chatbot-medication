package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.chatbot.medication.domain.model.trackers.ActivityEntry
import com.example.chatbot.medication.domain.model.trackers.PainEntry
import com.example.chatbot.medication.domain.model.trackers.SleepEntry
import com.example.chatbot.medication.domain.model.trackers.StiffnessEntry
import com.example.chatbot.medication.ui.format.formatInstantTime
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * The four log-row composables used by the Trackers tab's unified
 * "Today's log" feed.
 *
 * All four share a skeleton ([LogRowScaffold]) — a coloured square
 * icon on the left, title + time on the top row, a kind-specific
 * subtitle underneath, all tap-wrapped so the parent can route to
 * the matching edit screen. What changes between the four is (a)
 * the accent/pale colour pair, (b) the subtitle content, and (c)
 * the optional third row (pain gets an intensity bar nobody else
 * needs).
 *
 * The rows are deliberately lightweight: no card elevation, no
 * divider — the parent `TrackerTabScreen` handles separators so
 * different feeds (today / history) can style the boundary
 * differently without the row caring.
 */
@Composable
fun PainLogItem(
    entry: PainEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LogRowScaffold(
        title = "Pain \u00B7 ${entry.location.ifBlank { "Unspecified" }}",
        subtitle = entry.type.label,
        emoji = "\uD83D\uDD34",
        pale = MediAlarmColors.PainPale,
        timeLabel = formatInstantTime(entry.loggedAt),
        onClick = onClick,
        modifier = modifier,
        trailingContent = {
            Spacer(Modifier.height(4.dp))
            IntensityBar(intensity = entry.intensity, accent = MediAlarmColors.PainRed)
        },
    )
}

@Composable
fun StiffnessLogItem(
    entry: StiffnessEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LogRowScaffold(
        title = "Stiffness \u00B7 ${entry.location.ifBlank { "Unspecified" }}",
        subtitle = "${entry.movementAbility.emoji} ${entry.movementAbility.label}",
        emoji = "\uD83D\uDFE3",
        pale = MediAlarmColors.StiffnessPale,
        timeLabel = formatInstantTime(entry.loggedAt),
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun ActivityLogItem(
    entry: ActivityEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val distanceLabel = if (entry.distanceKm > 0.0) " \u00B7 ${formatDistance(entry.distanceKm)}km" else ""
    val sessionLabel = if (entry.sessions > 1) " \u00B7 ${entry.sessions} sessions" else ""
    LogRowScaffold(
        title = "${entry.kind.emoji} ${entry.kind.label}$distanceLabel",
        subtitle = "${entry.durationMinutes} min$sessionLabel",
        emoji = "\uD83D\uDD35",
        pale = MediAlarmColors.ActivityPale,
        timeLabel = formatInstantTime(entry.loggedAt),
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun SleepLogItem(
    entry: SleepEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LogRowScaffold(
        title = "Sleep \u00B7 ${entry.duration.label}",
        subtitle = "${entry.quality.emoji} ${entry.quality.label}",
        emoji = "\uD83D\uDFE2",
        pale = MediAlarmColors.SleepPale,
        timeLabel = formatInstantTime(entry.loggedAt),
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun LogRowScaffold(
    title: String,
    subtitle: String,
    emoji: String,
    pale: Color,
    timeLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(pale),
            contentAlignment = Alignment.Center,
        ) {
            Text(emoji, fontSize = 16.sp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MediAlarmColors.TextTertiary,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MediAlarmColors.TextSecondary,
            )
            trailingContent?.invoke()
        }
    }
}

/**
 * Horizontal 0–10 intensity meter, rendered only for pain rows.
 * Stripped down — no animation, no secondary text — because the
 * log feed is dense and a slim bar is more glanceable than another
 * line of numbers.
 */
@Composable
private fun IntensityBar(intensity: Int, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LinearProgressIndicator(
            progress = { intensity.coerceIn(0, 10) / 10f },
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = accent,
            trackColor = MediAlarmColors.Border,
        )
        Text(
            text = "$intensity",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * One-decimal render for distance that drops the decimal for whole
 * numbers, so `5.0` reads as `"5"` and `3.2` stays `"3.2"`. No
 * full-featured formatter because commonMain doesn't have one and
 * the log rows don't need locale-aware grouping for km values that
 * are almost always `<100`.
 */
private fun formatDistance(km: Double): String {
    val rounded = ((km * 10.0).toInt()).coerceAtLeast(0)
    val whole = rounded / 10
    val frac = rounded % 10
    return if (frac == 0) whole.toString() else "$whole.$frac"
}
