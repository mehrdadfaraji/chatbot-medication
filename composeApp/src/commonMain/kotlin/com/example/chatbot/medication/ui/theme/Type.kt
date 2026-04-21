package com.example.chatbot.medication.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.chatbot.generated.resources.Res
import com.example.chatbot.generated.resources.dm_sans_light
import com.example.chatbot.generated.resources.dm_sans_medium
import com.example.chatbot.generated.resources.dm_sans_regular
import com.example.chatbot.generated.resources.dm_serif_display_italic
import com.example.chatbot.generated.resources.dm_serif_display_regular
import org.jetbrains.compose.resources.Font

/**
 * DM Serif Display — used for hero titles and italic emphasis.
 *
 * Must be `@Composable` because [Font] reads the resource
 * asynchronously and the API is a composable producer by design.
 * Callers resolve it once per theme build and the result is cached
 * inside Compose's slot table.
 */
@Composable
fun dmSerifDisplay(): FontFamily = FontFamily(
    Font(Res.font.dm_serif_display_regular, FontWeight.Normal),
    Font(Res.font.dm_serif_display_italic, FontWeight.Normal, FontStyle.Italic),
)

/** DM Sans — body + labels. Light/Regular/Medium are the only weights
 *  the design uses; Bold/Black/etc are left out of the bundle to keep
 *  the app size down. */
@Composable
fun dmSans(): FontFamily = FontFamily(
    Font(Res.font.dm_sans_light, FontWeight.Light),
    Font(Res.font.dm_sans_regular, FontWeight.Normal),
    Font(Res.font.dm_sans_medium, FontWeight.Medium),
)

/**
 * MediAlarm's Material 3 [Typography] scale.
 *
 * ### Mapping to the design system
 *  - `headline*`  → serif, used for screen titles ("Your medications…").
 *  - `title*`     → sans medium, used for section titles / nav items.
 *  - `body*`      → sans regular, all running text.
 *  - `label*`     → sans medium, chips / badges / CTA buttons.
 *
 * Composable because it builds [FontFamily] instances that themselves
 * read compose resources.
 */
@Composable
fun MediAlarmTypography(): Typography {
    val serif = dmSerifDisplay()
    val sans = dmSans()
    return Typography(
        headlineLarge = TextStyle(fontFamily = serif, fontSize = 28.sp, fontWeight = FontWeight.Normal),
        headlineMedium = TextStyle(fontFamily = serif, fontSize = 22.sp, fontWeight = FontWeight.Normal),
        headlineSmall = TextStyle(fontFamily = serif, fontSize = 18.sp, fontWeight = FontWeight.Normal),

        bodyLarge = TextStyle(fontFamily = sans, fontSize = 16.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontFamily = sans, fontSize = 14.sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontFamily = sans, fontSize = 12.sp, fontWeight = FontWeight.Normal),

        labelLarge = TextStyle(fontFamily = sans, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = sans, fontSize = 11.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontFamily = sans, fontSize = 10.sp, fontWeight = FontWeight.Medium),

        titleLarge = TextStyle(fontFamily = sans, fontSize = 20.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontFamily = sans, fontSize = 16.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontFamily = sans, fontSize = 14.sp, fontWeight = FontWeight.Medium),
    )
}
