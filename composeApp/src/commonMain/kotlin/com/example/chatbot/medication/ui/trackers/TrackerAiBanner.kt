package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * Tracker twin of
 * [com.example.chatbot.medication.ui.appointment.AppointmentAiBanner].
 *
 * Same geometry and copy ("Filled in by AI · Based on '…'") as the
 * medication and appointment banners; the only variable is the
 * [accent] + [pale] pair, supplied by the calling log screen's
 * [TrackerTheme]. That keeps the user's mental model consistent:
 * the banner means the same thing on every form, but the colour
 * confirms which kind of log they're about to save.
 */
@Composable
fun TrackerAiBanner(
    originalText: String,
    accent: Color,
    pale: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MediAlarmColors.Border, RoundedCornerShape(16.dp))
            .background(pale)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "\u2728", fontSize = 14.sp, color = Color.White)
        }
        Column {
            Text(
                text = "Filled in by AI",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
            Text(
                text = "Based on \u201C$originalText\u201D",
                style = MaterialTheme.typography.bodySmall,
                color = MediAlarmColors.TextSecondary,
            )
        }
    }
}
