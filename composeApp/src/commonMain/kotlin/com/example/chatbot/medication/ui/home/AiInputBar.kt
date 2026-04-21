package com.example.chatbot.medication.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
 * Tap-to-open AI entry point shown at the bottom of the Home screen.
 *
 * Not a real text field — tapping it navigates to
 * [com.example.chatbot.medication.ui.ai.AiInputScreen] which owns the
 * actual input. This composable is purely a visual invitation ("try
 * typing something here") with a sparkle icon and a forward arrow.
 */
@Composable
fun AiInputBar(
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .border(1.5.dp, MediAlarmColors.Border, RoundedCornerShape(30.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MediAlarmColors.PrimaryPale),
            contentAlignment = Alignment.Center,
        ) { Text("\u2728", fontSize = 14.sp) }

        Text(
            text = placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = MediAlarmColors.TextTertiary,
            modifier = Modifier.weight(1f),
        )

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) { Text("\u2192", color = Color.White, fontSize = 12.sp) }
    }
}
