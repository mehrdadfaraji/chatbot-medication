package com.example.chatbot.medication.ui.appointment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Canonical chip row for picking how many minutes before an
 * appointment the reminder should fire.
 *
 * The underlying model field ([com.example.chatbot.medication.domain.model.Appointment.reminderMinutesBefore])
 * is an [Int] on purpose — the AI parser can pick any sensible value
 * ("an hour before" → 60, "the day before" → 1440, "5 minutes" → 5)
 * — but most users will tap a canonical option. The picker offers
 * four chips that cover 95% of real-world lead times; if the AI
 * supplied a non-canonical value, the row still renders, no chip is
 * highlighted, and the user can either keep it or tap a canonical
 * one. That's why the render loop doesn't auto-select anything.
 */
@Composable
fun ReminderPicker(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        15 to "15 min",
        30 to "30 min",
        60 to "1 hour",
        1440 to "1 day",
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (minutes, label) ->
            val isSelected = selected == minutes
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(30.dp))
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MediAlarmColors.AppointmentBlue else MediAlarmColors.Border,
                        shape = RoundedCornerShape(30.dp),
                    )
                    .background(
                        if (isSelected) MediAlarmColors.AppointmentBluePale else MaterialTheme.colorScheme.surface,
                    )
                    .clickable { onSelect(minutes) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MediAlarmColors.AppointmentBlue else MediAlarmColors.TextSecondary,
                )
            }
        }
    }
}
