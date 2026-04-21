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
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Generic tracker-success card shown after the AI parser classifies
 * an input as PAIN / STIFFNESS / ACTIVITY / SLEEP. Same three-section
 * layout as [ParsedAlarmCard] and [ParsedAppointmentCard] (colored
 * header, key/value rows, action bar) so the user recognises the
 * shape immediately — only the palette and field set change.
 *
 * ### Save + Discard (not Save + Edit)
 *
 * Reminders hand control back to their form screen on Save so the
 * user can tweak a dose or move a date before the scheduler arms.
 * Trackers are point-in-time logs — there's no scheduling layer to
 * review, and building four dedicated pre-fill edit flows just to
 * tweak one field that the user could re-type in the AI bar would
 * be gratuitous. So tracker cards offer **Save** (write straight to
 * the repo) or **Discard** (clear the card, user can try again).
 *
 * The caller supplies the palette ([headerColor]/[accentColor])
 * instead of the card branching on tracker kind internally so the
 * card stays tracker-agnostic and every palette decision lives in
 * `AiInputScreen`'s `when` block — that keeps the color/emoji
 * vocabulary co-located with the rest of the tracker theme.
 */
@Composable
fun ParsedTrackerCard(
    emoji: String,
    title: String,
    headerColor: Color,
    accentColor: Color,
    fields: List<Pair<String, String>>,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, headerColor),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerColor)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = emoji, fontSize = 16.sp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {
            fields.forEachIndexed { index, (key, value) ->
                TrackerFieldRow(key = key, value = value)
                if (index < fields.lastIndex) {
                    HorizontalDivider(
                        color = MediAlarmColors.Border,
                        thickness = 0.5.dp,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MediAlarmColors.Surface2)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSave,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            ) {
                Text(
                    text = "\u2713 Save",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
            OutlinedButton(
                onClick = onDiscard,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MediAlarmColors.Border),
            ) {
                Text(
                    text = "\u2715 Discard",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun TrackerFieldRow(key: String, value: String) {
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
