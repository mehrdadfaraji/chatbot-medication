package com.example.chatbot.medication.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.add.AddAlarmScreen
import com.example.chatbot.medication.ui.ai.AiChatMessage
import com.example.chatbot.medication.ui.ai.AiInputScreen
import com.example.chatbot.medication.ui.home.HomeScreen
import com.example.chatbot.medication.ui.home.SummaryUiModel
import com.example.chatbot.medication.ui.home.TimelineItemUiModel

/**
 * Top-level nav graph. Renders the current [Screen] from the
 * [MediAlarmNavController] and wires every screen's lambdas back to
 * navigation verbs.
 *
 * Wraps each destination in a [rememberSaveableStateHolder]
 * `SaveableStateProvider`, keyed by the screen's discriminator. That
 * preserves per-screen `remember` state (scroll positions, form
 * fields) across back nav — without it, tapping `AddAlarm` → back
 * would reset the home list's scroll position.
 *
 * ### Phase-2 static data
 *
 * The AI chat starts with a static greeting and `parsedAlarm` is
 * always `null`; tapping the send arrow appends the user's message
 * but doesn't yet invoke a real parser. Phase 4 replaces that
 * placeholder with a real Groq / on-device call.
 */
@Composable
fun MediAlarmNavGraph() {
    val navController = rememberMediAlarmNavController()
    val saveableStateHolder = rememberSaveableStateHolder()

    // Phase-2 AI chat state: owned here rather than in the screen so
    // messages survive back-nav from the Parse -> Edit round-trip.
    var aiMessages by remember {
        mutableStateOf(
            listOf(
                AiChatMessage(
                    text = "Hi! Tell me about your medication \u2014 e.g. " +
                        "\u201CAmoxicillin 500mg 3x daily for 7 days starting tomorrow.\u201D",
                    isUser = false,
                ),
            ),
        )
    }

    val current = navController.current
    saveableStateHolder.SaveableStateProvider(key = screenKey(current)) {
        when (current) {
            Screen.Home -> HomeScreen(
                summaryData = SummaryUiModel.preview(),
                timelineItems = TimelineItemUiModel.previewList(),
                onAddViaAi = { navController.navigate(Screen.AiInput) },
                onAddManually = { navController.navigate(Screen.AddAlarm()) },
                onBottomNav = { route -> handleBottomNav(navController, route) },
            )

            is Screen.AddAlarm -> AddAlarmScreen(
                prefill = current.prefill,
                onSave = { _, _, _, _, _, _, _ ->
                    // Phase 3 hooks the ViewModel in here.
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )

            Screen.AiInput -> AiInputScreen(
                messages = aiMessages,
                parsedAlarm = null, // Phase 4 populates after parsing.
                isLoading = false,
                onSend = { text ->
                    aiMessages = aiMessages + AiChatMessage(text = text, isUser = true)
                },
                onConfirm = { prefill -> savePrefilledAlarm(navController, prefill) },
                onEdit = { prefill ->
                    navController.navigate(Screen.AddAlarm(prefill = prefill))
                },
                onBack = { navController.popBackStack() },
            )

            Screen.MedicationsList -> PlaceholderScreen(title = "Medications")
            Screen.Settings -> PlaceholderScreen(title = "Settings")
        }
    }
}

private fun handleBottomNav(controller: MediAlarmNavController, route: String) {
    val target = when (route) {
        "home" -> Screen.Home
        "medications" -> Screen.MedicationsList
        "ai_input" -> Screen.AiInput
        "settings" -> Screen.Settings
        else -> return
    }
    // Bottom nav should not stack — tapping twice shouldn't grow the
    // back-stack indefinitely. Go to the target as a fresh root.
    controller.navigateToRoot(target)
}

private fun savePrefilledAlarm(
    controller: MediAlarmNavController,
    @Suppress("UNUSED_PARAMETER") prefill: MedicationAlarmPrefill,
) {
    // Phase 3: send `prefill` to the repository via a ViewModel. For
    // now we just return home so the flow is exercisable end-to-end.
    controller.navigateToRoot(Screen.Home)
}

/** Stable per-screen key so the `SaveableStateProvider` can cache state
 *  across navigation. For the AddAlarm destination we intentionally
 *  don't include the prefill — we want every "edit this parsed
 *  alarm" entry to reset form state. */
private fun screenKey(screen: Screen): String = when (screen) {
    Screen.Home -> "home"
    is Screen.AddAlarm -> "add_alarm"
    Screen.AiInput -> "ai_input"
    Screen.MedicationsList -> "medications"
    Screen.Settings -> "settings"
}

@Composable
private fun PlaceholderScreen(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$title \u2014 coming soon",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
