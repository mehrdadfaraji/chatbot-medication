package com.example.chatbot.medication.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Raw palette for the MediAlarm UI. These are the actual hex values
 * the designer picked — the Material color scheme (set up in
 * [MediAlarmTheme]) is composed *from* these, not alongside them.
 *
 * Keeping every colour as a named constant rather than inlining hex
 * literals in composables means:
 *  - palette changes happen in one file,
 *  - dark-mode variants can be added as siblings without touching UI code,
 *  - AI-parsed diff reviews read as "swap [Primary]" instead of "swap
 *    `Color(0xFF2D6A4F)` in 17 places".
 */
object MediAlarmColors {
    // --- Primary — forest green, medical-but-warm ---
    val Primary: Color = Color(0xFF2D6A4F)
    val PrimaryLight: Color = Color(0xFF52B788)
    val PrimaryPale: Color = Color(0xFFD8F3DC)

    // --- Accent — warm coral for CTAs ---
    val Accent: Color = Color(0xFFF4845F)
    val AccentPale: Color = Color(0xFFFDE8DF)

    // --- Surfaces ---
    val Background: Color = Color(0xFFF5F3EE)
    val Surface: Color = Color(0xFFFFFFFF)
    val Surface2: Color = Color(0xFFF0EDE6)

    // --- Text ---
    val TextPrimary: Color = Color(0xFF1A1A1A)
    val TextSecondary: Color = Color(0xFF5C5C5C)
    val TextTertiary: Color = Color(0xFF9A9A9A)

    // --- Borders ---
    val Border: Color = Color(0xFFE8E3D9)

    // --- Status colours used by dose-status badges ---
    val StatusTaken: Color = Color(0xFF2D6A4F)
    val StatusNext: Color = Color(0xFF2D6A4F)
    val StatusMissed: Color = Color(0xFFE76F51)
    val StatusLater: Color = Color(0xFF9A9A9A)

    // --- Dark-mode surfaces ---
    val DarkBackground: Color = Color(0xFF121714)
    val DarkSurface: Color = Color(0xFF1C2320)
    val DarkSurface2: Color = Color(0xFF242E29)
    val DarkBorder: Color = Color(0xFF2E3B34)
}
