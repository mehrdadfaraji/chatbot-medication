package com.example.chatbot.medication.ui.trackers

import androidx.compose.ui.graphics.Color
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Bundle of visual tokens for one tracker kind.
 *
 * Every tracker-area composable (log rows, log screens, the card
 * grid, the AI banner on the log forms) takes a [TrackerTheme]
 * instead of stamping its own colour literals, so the pale tint
 * on a log row and the button background on its edit screen are
 * guaranteed to stay in sync with the 2×2 grid card on the tab.
 *
 * Not a `Color` pair alone — we also carry the kind's [label] and
 * [emoji] so the same struct drives chip labels ("🔴 Pain"), card
 * headers, and log rows without each call site duplicating the
 * lookup.
 */
data class TrackerTheme(
    val accent: Color,
    val pale: Color,
    val label: String,
    val emoji: String,
)

/**
 * Resolve the visual tokens for a [TrackerKind]. Placed here (not on
 * the enum) so the domain stays Compose-free — the enum knows "I am
 * PAIN", this helper knows "on screen PAIN is red".
 */
fun themeFor(kind: TrackerKind): TrackerTheme = when (kind) {
    TrackerKind.PAIN -> TrackerTheme(
        accent = MediAlarmColors.PainRed,
        pale = MediAlarmColors.PainPale,
        label = "Pain",
        emoji = "\uD83D\uDD34",
    )
    TrackerKind.STIFFNESS -> TrackerTheme(
        accent = MediAlarmColors.StiffnessPurple,
        pale = MediAlarmColors.StiffnessPale,
        label = "Stiffness",
        emoji = "\uD83D\uDFE3",
    )
    TrackerKind.ACTIVITY -> TrackerTheme(
        accent = MediAlarmColors.ActivityBlue,
        pale = MediAlarmColors.ActivityPale,
        label = "Activity",
        emoji = "\uD83D\uDD35",
    )
    TrackerKind.SLEEP -> TrackerTheme(
        accent = MediAlarmColors.SleepGreen,
        pale = MediAlarmColors.SleepPale,
        label = "Sleep",
        emoji = "\uD83D\uDFE2",
    )
}
