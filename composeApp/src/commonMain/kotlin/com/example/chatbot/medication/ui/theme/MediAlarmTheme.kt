package com.example.chatbot.medication.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Root theme wrapper. Wrap the app entry point with this and every
 * composable picks up the right palette, typography and dark-mode
 * behaviour without per-screen boilerplate.
 *
 * Only a subset of Material's colour roles is overridden — the rest
 * keep sensible Material defaults derived from `primary`. That's
 * intentional: every role we override is one we actually read from
 * UI code (either directly as `MaterialTheme.colorScheme.primary` or
 * indirectly through `containerColor` / `border`). Anything else we'd
 * have to revisit every Material bump, so we let Material own it.
 */
@Composable
fun MediAlarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = MediAlarmColors.PrimaryLight,
            onPrimary = Color.Black,
            background = MediAlarmColors.DarkBackground,
            surface = MediAlarmColors.DarkSurface,
            onBackground = Color.White,
            onSurface = Color.White,
            outline = MediAlarmColors.DarkBorder,
        )
    } else {
        lightColorScheme(
            primary = MediAlarmColors.Primary,
            onPrimary = Color.White,
            background = MediAlarmColors.Background,
            surface = MediAlarmColors.Surface,
            onBackground = MediAlarmColors.TextPrimary,
            onSurface = MediAlarmColors.TextPrimary,
            outline = MediAlarmColors.Border,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MediAlarmTypography(),
        content = content,
    )
}
