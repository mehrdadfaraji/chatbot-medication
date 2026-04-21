package com.example.chatbot.medication.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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

/**
 * Hero card at the top of the Home screen: "X of Y taken", next-dose
 * time, remaining count, on a primary-coloured background with a
 * decorative translucent circle for depth.
 */
@Composable
fun SummaryCard(
    takenCount: Int,
    totalCount: Int,
    nextDoseTime: String?,
    remainingCount: Int,
    appointmentCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.primary)
            .padding(20.dp),
    ) {
        // Decorative circle, clipped by the card.
        Box(
            modifier = Modifier
                .size(120.dp)
                .offset(x = 200.dp, y = (-30).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .align(Alignment.TopEnd),
        )

        Column {
            Text(
                text = "TODAY'S PROGRESS",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (totalCount == 0 && appointmentCount > 0) {
                    "$appointmentCount appointment${if (appointmentCount == 1) "" else "s"} today"
                } else {
                    "$takenCount of $totalCount taken \u2713"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (nextDoseTime != null) {
                    SummaryPill(label = "Next", value = nextDoseTime)
                }
                if (totalCount > 0) {
                    SummaryPill(label = "$remainingCount", value = "remaining")
                }
                if (appointmentCount > 0 && totalCount > 0) {
                    SummaryPill(
                        label = "$appointmentCount",
                        value = "appt${if (appointmentCount == 1) "" else "s"}",
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(label: String, value: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}
