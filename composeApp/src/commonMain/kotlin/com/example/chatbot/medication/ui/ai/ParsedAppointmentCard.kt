package com.example.chatbot.medication.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.ui.format.formatDate
import com.example.chatbot.medication.ui.format.formatTime
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Blue-tinted twin of [ParsedAlarmCard], shown when the parser's
 * intent classifier returns `APPOINTMENT`.
 *
 * Same three-section layout (header bar, key/value list, Confirm /
 * Edit action row) so a user who's used the medication flow
 * recognises the shape immediately; the indigo accent and the
 * appointment-specific field set ("TYPE", "WHEN", "LOCATION", …)
 * are the only things that differ.
 *
 * Rows that would show empty values (optional [AppointmentPrefill.location]
 * / [AppointmentPrefill.provider]) collapse out of the layout rather
 * than render "—". Empty placeholders inside a tight "the AI knows"
 * card would undercut the user's confidence that the parser did its
 * job.
 */
@Composable
fun ParsedAppointmentCard(
    prefill: AppointmentPrefill,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, MediAlarmColors.AppointmentBlue),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MediAlarmColors.AppointmentBlue)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "\u2713", color = Color.White, fontSize = 16.sp)
                Text(
                    text = "Parsed appointment",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {
            ParsedRow("TYPE", "${prefill.type.emoji} ${prefill.type.label}")
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("TITLE", prefill.title.ifBlank { prefill.type.label })
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("WHEN", "${formatDate(prefill.date)} \u00B7 ${formatTime(prefill.time)}")
            if (prefill.location.isNotBlank()) {
                HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
                ParsedRow("LOCATION", prefill.location)
            }
            if (prefill.provider.isNotBlank()) {
                HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
                ParsedRow("PROVIDER", prefill.provider)
            }
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("REMIND", reminderLabel(prefill.reminderMinutesBefore))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MediAlarmColors.Surface2)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MediAlarmColors.AppointmentBlue,
                ),
            ) {
                Text(
                    text = "\u2713 Confirm & Save",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MediAlarmColors.Border),
            ) {
                Text(
                    text = "\u270E Edit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ParsedRow(key: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.labelSmall,
            color = MediAlarmColors.TextTertiary,
            letterSpacing = 1.sp,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun reminderLabel(minutes: Int): String = when (minutes) {
    0 -> "At start"
    in 1..59 -> "$minutes min before"
    60 -> "1 hour before"
    in 61..1439 -> "${minutes / 60} hours before"
    1440 -> "1 day before"
    else -> "${minutes / 1440} days before"
}
