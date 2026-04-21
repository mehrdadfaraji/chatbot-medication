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
 * Single appointment row in the Home timeline.
 *
 * Structurally identical to [MedicationTimelineItem] — same outer
 * layout (dot + card), same status-driven highlighting, same type
 * chip + status badge — but coloured [MediAlarmColors.AppointmentBlue]
 * so the user's eye can distinguish appointments from medications on
 * the unified feed without reading any labels.
 *
 * Tap is currently wired as a no-op (argument is optional). An
 * appointment-detail screen is out of scope for Phase 5; the plumbing
 * is in place for when that screen lands.
 */
@Composable
fun AppointmentTimelineItem(
    item: ScheduleItem.AppointmentItem,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val isNext = item.status == ScheduleStatus.NEXT
    val accent = MediAlarmColors.AppointmentBlue
    val accentPale = MediAlarmColors.AppointmentBluePale
    val cardColor = if (isNext) accentPale else MaterialTheme.colorScheme.surface
    val borderColor = if (isNext) accent else MediAlarmColors.Border
    val titleColor = if (isNext) accent else MaterialTheme.colorScheme.onSurface
    val timeColor = if (isNext) accent else MediAlarmColors.TextTertiary

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppointmentTimelineDot(item = item)

        Card(
            modifier = Modifier
                .weight(1f)
                .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor),
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                TypeChip(
                    label = "${item.type.emoji} Appointment",
                    tintColor = accent,
                    tintPale = accentPale,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = titleColor,
                    )
                    Text(
                        text = item.time,
                        style = MaterialTheme.typography.labelMedium,
                        color = timeColor,
                    )
                }

                if (item.location.isNotBlank() || item.provider.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    val detail = buildString {
                        if (item.provider.isNotBlank()) append(item.provider)
                        if (item.provider.isNotBlank() && item.location.isNotBlank()) append(" \u00B7 ")
                        if (item.location.isNotBlank()) append(item.location)
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MediAlarmColors.TextSecondary,
                    )
                }

                Spacer(Modifier.height(6.dp))
                StatusBadge(status = item.status, isAppointment = true)
            }
        }
    }
}

@Composable
private fun AppointmentTimelineDot(item: ScheduleItem.AppointmentItem) {
    val accent = MediAlarmColors.AppointmentBlue
    val accentPale = MediAlarmColors.AppointmentBluePale
    val (bg, glyph, glyphColor) = when (item.status) {
        // Past appointments keep the type emoji (📅, 🦷 …) rather
        // than collapsing to a check-mark the way completed doses
        // do — the glyph is the row's identity cue and the status
        // badge already says "Done". Medication DONE uses a check
        // because the *user action* (tap-to-take) is the point of
        // that state; for appointments, "done" is just clock-elapse.
        ScheduleStatus.DONE -> Triple(accentPale, item.type.emoji, accent)
        ScheduleStatus.NEXT -> Triple(accent, item.type.emoji, Color.White)
        ScheduleStatus.LATER -> Triple(MediAlarmColors.Surface2, item.type.emoji, MediAlarmColors.TextTertiary)
        ScheduleStatus.MISSED -> Triple(MediAlarmColors.AccentPale, item.type.emoji, MediAlarmColors.Accent)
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
