package com.example.chatbot.medication.ui.add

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
import com.example.chatbot.medication.domain.model.Frequency
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Horizontally scrolling chooser for [Frequency]. Each cell is an
 * emoji + short label; the selected one gets a primary-tinted
 * background and a thicker primary border so the choice is obvious
 * at a glance.
 *
 * Lives in `ui/add/` rather than `components/` because it's specific
 * to the Add Alarm form — it assumes the presence of a frequency
 * field and maps 1:1 to [Frequency] cases.
 */
@Composable
fun FrequencySelector(
    selected: Frequency,
    onSelect: (Frequency) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        FrequencyOption(Frequency.ONCE_DAILY, "\u2600\uFE0F", "Once daily"),
        FrequencyOption(Frequency.TWICE_DAILY, "\uD83D\uDD01", "Twice daily"),
        FrequencyOption(Frequency.THREE_TIMES_DAILY, "\uD83D\uDC8A", "3\u00D7 daily"),
        FrequencyOption(Frequency.FOUR_TIMES_DAILY, "\u23F0", "4\u00D7 daily"),
        FrequencyOption(Frequency.CUSTOM, "\u270F\uFE0F", "Custom"),
    )

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = options, key = { it.frequency }) { option ->
            FrequencyChip(
                option = option,
                isSelected = option.frequency == selected,
                onClick = { onSelect(option.frequency) },
            )
        }
    }
}

@Composable
private fun FrequencyChip(
    option: FrequencyOption,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MediAlarmColors.Border,
                shape = RoundedCornerShape(12.dp),
            )
            .background(
                if (isSelected) MediAlarmColors.PrimaryPale else MaterialTheme.colorScheme.surface,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(option.emoji, fontSize = 20.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = option.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MediAlarmColors.TextSecondary,
        )
    }
}

private data class FrequencyOption(
    val frequency: Frequency,
    val emoji: String,
    val label: String,
)
