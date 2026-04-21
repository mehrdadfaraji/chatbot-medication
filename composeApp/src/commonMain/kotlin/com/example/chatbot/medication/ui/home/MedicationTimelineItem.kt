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
 * Single medication row in the Home timeline.
 *
 * Layout: a circular timeline dot on the left (whose glyph depends on
 * the [ScheduleStatus]) and a rounded card on the right with the
 * medication name, time, dose + course progress, and a status badge.
 * The `NEXT` variant highlights the whole card — primary-tinted
 * background, primary-coloured border, primary-coloured text — so the
 * dose the user should take soonest is visually obvious even without
 * reading the labels.
 *
 * Only NEXT/LATER/MISSED rows react to taps (DONE is terminal — you
 * can't un-take a dose from this surface).
 */
@Composable
fun MedicationTimelineItem(
    item: ScheduleItem.MedicationItem,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val isNext = item.status == ScheduleStatus.NEXT
    val cardColor = if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.surface
    val borderColor = if (isNext) MaterialTheme.colorScheme.primary
        else MediAlarmColors.Border
    val nameColor = if (isNext) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurface
    val timeColor = if (isNext) MaterialTheme.colorScheme.primary
        else MediAlarmColors.TextTertiary

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        MedicationTimelineDot(status = item.status)

        Card(
            modifier = Modifier
                .weight(1f)
                .let { base ->
                    if (onClick != null && item.status != ScheduleStatus.DONE) {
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
                TypeChip(
                    label = "\uD83D\uDC8A Medication",
                    tintColor = MaterialTheme.colorScheme.primary,
                    tintPale = MediAlarmColors.PrimaryPale,
                )
                Spacer(Modifier.height(6.dp))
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
                StatusBadge(status = item.status, isAppointment = false)
            }
        }
    }
}

@Composable
private fun MedicationTimelineDot(status: ScheduleStatus) {
    val bg = when (status) {
        ScheduleStatus.DONE -> MediAlarmColors.PrimaryPale
        ScheduleStatus.NEXT -> MaterialTheme.colorScheme.primary
        ScheduleStatus.MISSED -> MediAlarmColors.AccentPale
        ScheduleStatus.LATER -> MediAlarmColors.Surface2
    }
    val glyph = when (status) {
        ScheduleStatus.DONE -> "\u2713"
        ScheduleStatus.NEXT -> "\uD83D\uDC8A"
        ScheduleStatus.MISSED -> "!"
        ScheduleStatus.LATER -> "\u25CB"
    }
    val glyphColor = when (status) {
        ScheduleStatus.DONE -> MediAlarmColors.Primary
        ScheduleStatus.NEXT -> Color.White
        ScheduleStatus.MISSED -> MediAlarmColors.Accent
        ScheduleStatus.LATER -> MediAlarmColors.TextTertiary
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

/**
 * Small pill badge — "Medication" or "Appointment" — at the top of
 * each timeline card so the user can tell the row type at a glance
 * even before reading title/name. The colour comes from the row type,
 * not the status.
 */
@Composable
internal fun TypeChip(
    label: String,
    tintColor: Color,
    tintPale: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(tintPale)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tintColor,
        )
    }
}

/**
 * Status-specific badge pill. Lives here (shared with
 * [AppointmentTimelineItem]) so both row types stay in visual
 * lockstep when the status palette evolves.
 */
@Composable
internal fun StatusBadge(status: ScheduleStatus, isAppointment: Boolean) {
    val appointmentTint = MediAlarmColors.AppointmentBlue
    val appointmentPale = MediAlarmColors.AppointmentBluePale
    val medTint = MediAlarmColors.Primary
    val medPale = MediAlarmColors.PrimaryPale

    val (label, bg, fg) = when (status) {
        ScheduleStatus.DONE -> if (isAppointment) {
            Triple("Done", appointmentPale, appointmentTint)
        } else {
            Triple("Taken", medPale, medTint)
        }
        ScheduleStatus.NEXT -> if (isAppointment) {
            // "Coming up" reads as a time-bound heads-up for a visit;
            // "Up next" fits a dose more naturally, so we keep the
            // per-type copy split even though the underlying status
            // is the same.
            Triple("Coming up", appointmentTint, Color.White)
        } else {
            Triple("Up next", medTint, Color.White)
        }
        ScheduleStatus.MISSED -> Triple("Missed", MediAlarmColors.AccentPale, MediAlarmColors.Accent)
        ScheduleStatus.LATER -> Triple("Later", MediAlarmColors.Surface2, MediAlarmColors.TextTertiary)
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
