package com.example.chatbot.medication.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * One turn in the AI conversation. User messages are right-aligned
 * with a primary-tinted bubble and a "tail" on the bottom-right; AI
 * messages are left-aligned with a surface bubble, outlined border,
 * and tail on the bottom-left.
 *
 * Intentionally not reusing the chatbot app's `ChatMessageBubble` —
 * this feature's aesthetic (shape radii, primary tint choices) is
 * divergent enough that a shared component would end up as an
 * ever-growing switch over a `variant` parameter.
 */
data class AiChatMessage(
    val text: String,
    val isUser: Boolean,
)

@Composable
fun ChatBubble(
    message: AiChatMessage,
    modifier: Modifier = Modifier,
) {
    val bg = if (message.isUser) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val textColor = if (message.isUser) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    // Tail cut on the bottom-right for user, bottom-left for AI.
    val shape = if (message.isUser) {
        RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    } else {
        RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .align(if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(bg)
                .then(
                    if (!message.isUser) {
                        Modifier.border(1.dp, MediAlarmColors.Border, shape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
            )
        }
    }
}
