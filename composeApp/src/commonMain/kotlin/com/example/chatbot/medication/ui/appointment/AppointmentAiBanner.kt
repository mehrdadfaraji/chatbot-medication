package com.example.chatbot.medication.ui.appointment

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
 * Blue counterpart to [com.example.chatbot.medication.ui.components.AiBanner].
 *
 * The two banners are visually twinned (same geometry, same "filled
 * in by AI · Based on '…'" copy) but colour-keyed to the reminder
 * kind they belong to, so a user landing on the appointment form can
 * tell at a glance they're looking at an appointment, not a medication.
 */
@Composable
fun AppointmentAiBanner(
    originalText: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MediAlarmColors.Border, RoundedCornerShape(16.dp))
            .background(MediAlarmColors.AppointmentBluePale)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MediAlarmColors.AppointmentBlue),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "\u2728", fontSize = 14.sp, color = Color.White)
        }
        Column {
            Text(
                text = "Filled in by AI",
                style = MaterialTheme.typography.labelMedium,
                color = MediAlarmColors.AppointmentBlue,
            )
            Text(
                text = "Based on \u201C$originalText\u201D",
                style = MaterialTheme.typography.bodySmall,
                color = MediAlarmColors.TextSecondary,
            )
        }
    }
}
