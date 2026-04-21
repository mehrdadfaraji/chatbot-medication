package com.example.chatbot.medication.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Single row in the Home screen's "Schedule" timeline.
 *
 * Layout: a circular timeline dot on the left (whose glyph depends on
 * the [TimelineStatus]) and a rounded card on the right with the
 * medication name, time, dose + course progress, and a small status
 * badge. The `NEXT` variant highlights the whole card — primary-tinted
 * background, primary-coloured border, primary-coloured text — so the
 * dose the user should take soonest is visually obvious even without
 * reading the labels.
 */
@Composable
fun MedicationTimelineItem(
    item: TimelineItemUiModel,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val cardColor = when (item.status) {
        TimelineStatus.NEXT -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when (item.status) {
        TimelineStatus.NEXT -> MaterialTheme.colorScheme.primary
        else -> MediAlarmColors.Border
    }
    val nameColor = if (item.status == TimelineStatus.NEXT) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val timeColor = if (item.status == TimelineStatus.NEXT) {
        MaterialTheme.colorScheme.primary
    } else {
        MediAlarmColors.TextTertiary
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        TimelineDot(status = item.status)

        Card(
            modifier = Modifier
                .weight(1f)
                .let { base ->
                    // Only doses that aren't TAKEN react to taps — once
                    // marked, re-tapping should be a no-op so the user
                    // can't accidentally bounce the state.
                    if (onClick != null && item.status != TimelineStatus.TAKEN) {
                        base.clickable(onClick = onClick)
                    } else {
                        base
                    }
                },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor),
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = nameColor,
                    )
                    Text(
                        text = item.time,
                        style = MaterialTheme.typography.labelMedium,
                        color = timeColor,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${item.dosage} \u00B7 ${item.dayProgress}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MediAlarmColors.TextSecondary,
                )
                Spacer(Modifier.height(6.dp))
                StatusBadge(status = item.status)
            }
        }
    }
}

@Composable
private fun TimelineDot(status: TimelineStatus) {
    val bg = when (status) {
        TimelineStatus.TAKEN -> MediAlarmColors.PrimaryPale
        TimelineStatus.NEXT -> MaterialTheme.colorScheme.primary
        TimelineStatus.MISSED -> MediAlarmColors.AccentPale
        TimelineStatus.LATER -> MediAlarmColors.Surface2
    }
    val glyph = when (status) {
        TimelineStatus.TAKEN -> "\u2713" // check
        TimelineStatus.NEXT -> "\uD83D\uDC8A" // pill
        TimelineStatus.MISSED -> "!"
        TimelineStatus.LATER -> "\u25CB" // hollow circle
    }
    val glyphColor = when (status) {
        TimelineStatus.TAKEN -> MediAlarmColors.Primary
        TimelineStatus.NEXT -> Color.White
        TimelineStatus.MISSED -> MediAlarmColors.Accent
        TimelineStatus.LATER -> MediAlarmColors.TextTertiary
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = glyph, fontSize = 14.sp, color = glyphColor)
    }
}

@Composable
private fun StatusBadge(status: TimelineStatus) {
    val label: String
    val bg: Color
    val fg: Color
    when (status) {
        TimelineStatus.TAKEN -> {
            label = "Taken"
            bg = MediAlarmColors.PrimaryPale
            fg = MediAlarmColors.Primary
        }
        TimelineStatus.NEXT -> {
            label = "Up next"
            bg = MediAlarmColors.Primary
            fg = Color.White
        }
        TimelineStatus.MISSED -> {
            label = "Missed"
            bg = MediAlarmColors.AccentPale
            fg = MediAlarmColors.Accent
        }
        TimelineStatus.LATER -> {
            label = "Later"
            bg = MediAlarmColors.Surface2
            fg = MediAlarmColors.TextTertiary
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
        )
    }
}
