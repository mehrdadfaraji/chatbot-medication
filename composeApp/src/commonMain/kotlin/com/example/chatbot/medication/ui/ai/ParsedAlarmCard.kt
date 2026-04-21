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
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.format.formatDate
import com.example.chatbot.medication.ui.format.formatTime
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * "The AI understood this" preview card shown in the chat after
 * parsing succeeds. Three sections:
 *  1. Green header bar with a check and "Parsed successfully".
 *  2. A key/value list of the parsed fields with dividers between.
 *  3. Confirm / Edit action row on a dimmed background.
 *
 * Confirm commits the alarm as-is; Edit routes to `AddAlarmScreen`
 * with the same values pre-filled so the user can tweak a detail
 * before saving. The screen-level call site encodes that logic; this
 * composable is pure layout.
 */
@Composable
fun ParsedAlarmCard(
    prefill: MedicationAlarmPrefill,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("\u2713", color = Color.White, fontSize = 16.sp)
                Text(
                    text = "Parsed successfully",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {
            ParsedRow("MEDICATION", prefill.name)
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("DOSAGE", prefill.dosage)
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("FREQUENCY", prefill.frequency.label)
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow(
                key = "TIMES",
                value = prefill.times.joinToString(" \u00B7 ") { formatTime(it) },
            )
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("START", formatDate(prefill.startDate))
            HorizontalDivider(color = MediAlarmColors.Border, thickness = 0.5.dp)
            ParsedRow("END", formatDate(prefill.endDate))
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
                    containerColor = MaterialTheme.colorScheme.primary,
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
