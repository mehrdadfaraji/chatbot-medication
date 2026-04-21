package com.example.chatbot.medication.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.ui.theme.MediAlarmColors

/**
 * Bottom navigation bar. Four destinations — Home, Meds list,
 * Schedule (all appointments), Trackers (log feed + 4 kinds).
 *
 * The AI "Add" entry that used to live here has been replaced by
 * the prominent AI input bar on the Home screen itself; making
 * Schedule a first-class tab surfaces future appointments that the
 * today-only home timeline filters out, which is the more common
 * navigation we care about. Settings used to own the fourth slot
 * but trackers displaced it — logging pain/sleep/activity is a
 * daily activity, flipping a theme toggle is not — and Settings
 * is now reachable from a gear icon on the Home header.
 *
 * Icons use emoji so we don't depend on a Material icon package or
 * ship SVG assets through compose-resources. The selected tint still
 * comes from the theme, so dark mode gets the right contrast for
 * free.
 */
@Composable
fun MediAlarmBottomNav(
    selectedRoute: String,
    onNavigate: (String) -> Unit,
) {
    val items = listOf(
        BottomNavEntry(route = "home", icon = "\uD83C\uDFE0", label = "Home"),
        BottomNavEntry(route = "meds", icon = "\uD83D\uDC8A", label = "Meds"),
        BottomNavEntry(route = "schedule", icon = "\uD83D\uDCC5", label = "Schedule"),
        BottomNavEntry(route = "trackers", icon = "\uD83D\uDCCA", label = "Trackers"),
    )
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        items.forEach { entry ->
            NavigationBarItem(
                selected = selectedRoute == entry.route,
                onClick = { onNavigate(entry.route) },
                icon = { Text(entry.icon, fontSize = 20.sp) },
                label = {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MediAlarmColors.PrimaryPale,
                ),
            )
        }
    }
}

private data class BottomNavEntry(
    val route: String,
    val icon: String,
    val label: String,
)
