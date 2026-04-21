package com.example.chatbot.medication.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.chatbot.medication.data.remote.MedicationParserRepository
import com.example.chatbot.medication.data.repository.InMemoryMedicationRepository
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.ui.add.AddAlarmScreen
import com.example.chatbot.medication.ui.add.AddAlarmViewModel
import com.example.chatbot.medication.ui.ai.AiInputScreen
import com.example.chatbot.medication.ui.ai.AiInputViewModel
import com.example.chatbot.medication.ui.home.HomeScreen
import com.example.chatbot.medication.ui.home.HomeViewModel

/**
 * Top-level nav graph. Renders the current [Screen] from the
 * [MediAlarmNavController] and wires every screen's lambdas back to
 * navigation verbs.
 *
 * Wraps each destination in a [rememberSaveableStateHolder]
 * `SaveableStateProvider`, keyed by the screen's discriminator. That
 * preserves per-screen `remember` state (scroll positions, form
 * fields) across back nav.
 *
 * ### ViewModel ownership
 *
 * Phase 3 wires two ViewModels:
 *
 *  - [HomeViewModel] is hoisted to the graph level with a single
 *    `remember` so its subscription to the repository stays alive
 *    across back-nav from `AddAlarm`. When the form saves a new
 *    alarm, the repo's `observeActiveOnDate` flow re-emits and the
 *    home timeline refreshes automatically — no manual reload hook.
 *
 *  - [AddAlarmViewModel] is constructed inside the `AddAlarm` branch
 *    so every entry into the form gets a fresh instance. The form's
 *    local field state (`remember { mutableStateOf(...) }`) is
 *    recreated at the same time, so a save-then-add-another flow
 *    starts cleanly without any "reset" method.
 *
 *  - [AiInputViewModel] is hoisted to the graph level too, for a
 *    different reason: we want the chat transcript to survive the
 *    "type → parse → tap Edit → AddAlarm → back" round-trip. A
 *    fresh VM per entry would wipe the conversation the moment the
 *    user opens the form to tweak one field.
 *
 * The [InMemoryMedicationRepository] itself is instantiated once per
 * graph composition — both the home VM and the add-alarm VM share
 * that same instance, which is what makes "save alarm → home
 * timeline updates" work.
 *
 * ### Phase-4 AI wiring
 *
 * The parser repository is passed in from [com.example.chatbot.App]
 * so its `HttpClient` is built exactly once per Activity/scene. The
 * [AiInputViewModel] owns the chat transcript + parsed-card state;
 * the screen is a pure consumer.
 */
@Composable
fun MediAlarmNavGraph(parser: MedicationParserRepository) {
    val navController = rememberMediAlarmNavController()
    val saveableStateHolder = rememberSaveableStateHolder()

    val repository = remember { InMemoryMedicationRepository() }
    val homeViewModel = remember(repository) { HomeViewModel(repository) }
    val aiInputViewModel = remember(parser) { AiInputViewModel(parser) }

    val current = navController.current
    saveableStateHolder.SaveableStateProvider(key = screenKey(current)) {
        when (current) {
            Screen.Home -> HomeScreen(
                viewModel = homeViewModel,
                onAddViaAi = { navController.navigate(Screen.AiInput) },
                onAddManually = { navController.navigate(Screen.AddAlarm()) },
                onBottomNav = { route -> handleBottomNav(navController, route) },
            )

            is Screen.AddAlarm -> {
                // Fresh VM per visit — form state and validation errors
                // should never leak between entries.
                val addViewModel = remember(repository) { AddAlarmViewModel(repository) }
                AddAlarmScreen(
                    viewModel = addViewModel,
                    prefill = current.prefill,
                    onSaved = {
                        // On success go all the way back to Home; this
                        // handles both "add from home" (popBack = home)
                        // and "edit parsed alarm from AI" (popBack =
                        // AI, which we skip to land on Home).
                        navController.navigateToRoot(Screen.Home)
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            Screen.AiInput -> AiInputScreen(
                viewModel = aiInputViewModel,
                onConfirm = { prefill -> navigateToPrefilledForm(navController, prefill) },
                onEdit = { prefill -> navigateToPrefilledForm(navController, prefill) },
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

/**
 * Carry a parser-produced [MedicationAlarmPrefill] into the form.
 * Both "Confirm & Save" and "Edit" take the same path — the form
 * screen itself handles whether the banner shows an "AI filled this
 * in" context or a "Review & Save" header based on prefill presence.
 */
private fun navigateToPrefilledForm(
    controller: MediAlarmNavController,
    prefill: MedicationAlarmPrefill,
) {
    controller.navigate(Screen.AddAlarm(prefill = prefill))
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
