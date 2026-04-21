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
 * Bottom navigation bar. Four destinations — home, meds list, AI add,
 * settings.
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
        BottomNavEntry(route = "medications", icon = "\uD83D\uDCCB", label = "Medications"),
        BottomNavEntry(route = "ai_input", icon = "\u2728", label = "Add"),
        BottomNavEntry(route = "settings", icon = "\u2699\uFE0F", label = "Settings"),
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
