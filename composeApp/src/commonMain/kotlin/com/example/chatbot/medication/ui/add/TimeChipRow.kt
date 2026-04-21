package com.example.chatbot.medication.ui.add

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import com.example.chatbot.medication.ui.format.formatTime
import com.example.chatbot.medication.ui.theme.MediAlarmColors
import kotlinx.datetime.LocalTime

/**
 * Row of "8:00 AM" chips for the currently configured alarm times,
 * plus a trailing "+ Add" chip that invites the user to pick another
 * time via a platform time picker.
 *
 * Uses [FlowRow] (experimental but stable on CMP 1.10) so the chips
 * wrap onto multiple lines — a 4x-daily schedule with custom times
 * can exceed one row on narrow devices and we don't want the row to
 * clip or scroll horizontally.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeChipRow(
    times: List<LocalTime>,
    onRemove: (LocalTime) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        times.forEach { time ->
            TimeChip(time = time, onRemove = { onRemove(time) })
        }
        AddTimeChip(onClick = onAdd)
    }
}

@Composable
private fun TimeChip(time: LocalTime, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .border(1.5.dp, MediAlarmColors.Primary, RoundedCornerShape(30.dp))
            .background(MediAlarmColors.PrimaryPale)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = formatTime(time),
            style = MaterialTheme.typography.labelMedium,
            color = MediAlarmColors.Primary,
        )
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(MediAlarmColors.Primary)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Text("\u00D7", color = Color.White, fontSize = 11.sp, lineHeight = 11.sp)
        }
    }
}

@Composable
private fun AddTimeChip(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .border(1.dp, MediAlarmColors.Border, RoundedCornerShape(30.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = "+ Add",
            style = MaterialTheme.typography.labelMedium,
            color = MediAlarmColors.TextTertiary,
        )
    }
}
