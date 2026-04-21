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

    // --- Appointment accent — indigo blue, paired with the green
    //     primary so the two reminder kinds are colour-distinct at a
    //     glance on the unified timeline. [AppointmentBlue] drives
    //     buttons / badges / highlighted cards; [AppointmentBluePale]
    //     is the 10% tint used for surfaces (parsed-appointment card,
    //     active timeline dot background, type-chip selected fill).
    val AppointmentBlue: Color = Color(0xFF4361EE)
    val AppointmentBluePale: Color = Color(0xFFE6EAFD)
    val AppointmentBlueDeep: Color = Color(0xFF2F3FAB)

    // --- Tracker palette — four kinds, each with a saturated accent
    //     for buttons/badges/borders and a pale tint for card
    //     surfaces. Chosen so the 2×2 grid on the Trackers tab is
    //     distinguishable at a glance even without reading the
    //     labels: red/purple are warm + cool in the same row, blue +
    //     green in the next row. Deliberately avoids the primary
    //     forest green and the appointment indigo so the four
    //     "log kinds" read as a separate family from the "reminder
    //     kinds" elsewhere in the app.
    val PainRed: Color = Color(0xFFC1440E)
    val PainPale: Color = Color(0xFFFDEEE8)
    val StiffnessPurple: Color = Color(0xFF7B5EA7)
    val StiffnessPale: Color = Color(0xFFF0EBF9)
    val ActivityBlue: Color = Color(0xFF0077B6)
    val ActivityPale: Color = Color(0xFFE0F2FF)
    val SleepGreen: Color = Color(0xFF1B4332)
    val SleepPale: Color = Color(0xFFD8F3E0)

    // --- Dark-mode surfaces ---
    val DarkBackground: Color = Color(0xFF121714)
    val DarkSurface: Color = Color(0xFF1C2320)
    val DarkSurface2: Color = Color(0xFF242E29)
    val DarkBorder: Color = Color(0xFF2E3B34)
}
