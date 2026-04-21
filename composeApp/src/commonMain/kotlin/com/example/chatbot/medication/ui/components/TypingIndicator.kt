package com.example.chatbot.medication.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Three bouncing dots in a chat-bubble shape — the classic "the AI is
 * thinking" affordance. Each dot fades on its own offset phase of a
 * shared infinite transition, so the three are always staggered.
 *
 * Kept intentionally lightweight (no `scale` animation, no spring
 * physics) — the goal is "yes, something is happening" signal, not a
 * motion showcase. Costs one infinite-transition composition on
 * screen at a time.
 */
@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
            .background(MaterialTheme.colorScheme.surface)
            .size(width = 60.dp, height = 32.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        TypingDot(transition, phaseMillis = 0)
        TypingDot(transition, phaseMillis = 160)
        TypingDot(transition, phaseMillis = 320)
    }
}

@Composable
private fun TypingDot(
    transition: androidx.compose.animation.core.InfiniteTransition,
    phaseMillis: Int,
) {
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing, delayMillis = phaseMillis),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot-$phaseMillis",
    )
    Box(
        modifier = Modifier
            .size(6.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface),
    )
    Box(modifier = Modifier.size(3.dp))
}
