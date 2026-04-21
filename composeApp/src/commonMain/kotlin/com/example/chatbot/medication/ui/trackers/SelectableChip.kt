package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Pill-shaped select-one chip used throughout the log-tracker forms
 * for location presets, pain types, activity kinds, and sleep
 * duration buckets.
 *
 * Generic over [accent] / [pale] so the same composable renders in
 * red on LogPain and purple on LogStiffness without four near-identical
 * copies. Selection is communicated through three coordinated
 * deltas (border width, border colour, fill colour, text colour) —
 * just a colour swap isn't enough to pop off the pale tracker
 * backgrounds in the design.
 */
@Composable
fun SelectableChip(
    label: String,
    isSelected: Boolean,
    accent: Color,
    pale: Color,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(30.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accent else MediAlarmColors.Border,
                shape = RoundedCornerShape(30.dp),
            )
            .background(if (isSelected) pale else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) accent else MediAlarmColors.TextSecondary,
        )
    }
}
