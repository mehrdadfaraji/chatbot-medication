package com.example.chatbot.medication.ui.appointment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.domain.model.AppointmentType
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Horizontally scrolling chooser for [AppointmentType].
 *
 * Visual twin of the medication [com.example.chatbot.medication.ui.add.FrequencySelector]
 * but tinted [MediAlarmColors.AppointmentBlue] instead of primary
 * green — same chip geometry, same selection affordance, different
 * accent. Two selectors with identical visual grammar means a user
 * who's learned the medication form already knows how to use the
 * appointment form.
 */
@Composable
fun AppointmentTypeSelector(
    selected: AppointmentType,
    onSelect: (AppointmentType) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = AppointmentType.entries, key = { it.name }) { type ->
            AppointmentTypeChip(
                type = type,
                isSelected = type == selected,
                onClick = { onSelect(type) },
            )
        }
    }
}

@Composable
private fun AppointmentTypeChip(
    type: AppointmentType,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MediAlarmColors.AppointmentBlue else MediAlarmColors.Border,
                shape = RoundedCornerShape(12.dp),
            )
            .background(
                if (isSelected) MediAlarmColors.AppointmentBluePale else MaterialTheme.colorScheme.surface,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text = type.emoji, fontSize = 20.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = type.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MediAlarmColors.AppointmentBlue else MediAlarmColors.TextSecondary,
        )
    }
}
