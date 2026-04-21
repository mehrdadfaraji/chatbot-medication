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
import com.example.chatbot.medication.data.remote.HealthParserRepository
import com.example.chatbot.medication.domain.model.AppointmentPrefill
import com.example.chatbot.medication.domain.model.MedicationAlarmPrefill
import com.example.chatbot.medication.domain.model.trackers.ActivityPrefill
import com.example.chatbot.medication.domain.model.trackers.PainPrefill
import com.example.chatbot.medication.domain.model.trackers.SleepPrefill
import com.example.chatbot.medication.domain.model.trackers.StiffnessPrefill
import com.example.chatbot.medication.domain.model.trackers.TrackerEntry
import com.example.chatbot.medication.domain.model.trackers.TrackerKind
import com.example.chatbot.medication.domain.repository.AppointmentRepository
import com.example.chatbot.medication.domain.repository.MedicationAlarmRepository
import com.example.chatbot.medication.domain.repository.TrackerRepository
import com.example.chatbot.medication.ui.add.AddAlarmScreen
import com.example.chatbot.medication.ui.add.AddAlarmViewModel
import com.example.chatbot.medication.ui.ai.AiInputScreen
import com.example.chatbot.medication.ui.ai.AiInputViewModel
import com.example.chatbot.medication.ui.appointment.AddAppointmentScreen
import com.example.chatbot.medication.ui.appointment.AddAppointmentViewModel
import com.example.chatbot.medication.ui.home.HomeScreen
import com.example.chatbot.medication.ui.home.HomeViewModel
import com.example.chatbot.medication.ui.schedule.ScheduleScreen
import com.example.chatbot.medication.ui.schedule.ScheduleViewModel
import com.example.chatbot.medication.ui.trackers.LogActivityScreen
import com.example.chatbot.medication.ui.trackers.LogActivityViewModel
import com.example.chatbot.medication.ui.trackers.LogPainScreen
import com.example.chatbot.medication.ui.trackers.LogPainViewModel
import com.example.chatbot.medication.ui.trackers.LogSleepScreen
import com.example.chatbot.medication.ui.trackers.LogSleepViewModel
import com.example.chatbot.medication.ui.trackers.LogStiffnessScreen
import com.example.chatbot.medication.ui.trackers.LogStiffnessViewModel
import com.example.chatbot.medication.ui.trackers.TrackerTabScreen
import com.example.chatbot.medication.ui.trackers.TrackerTabViewModel

/**
 * Top-level nav graph. Renders the current [Screen] from the
 * [MediAlarmNavController] and wires every screen's lambdas back to
 * navigation verbs.
 *
 * Wraps each destination in a [rememberSaveableStateHolder]
 * `SaveableStateProvider`, keyed by the screen's discriminator.
 * That preserves per-screen `remember` state (scroll positions,
 * form fields) across back nav.
 *
 * ### ViewModel ownership
 *
 *  - [HomeViewModel] / [TrackerTabViewModel] are hoisted to the
 *    graph level with a single `remember` so their repo
 *    subscriptions stay alive across back-nav from a child form.
 *    When a save or delete completes on the child, the repo's
 *    reactive flow re-emits and the tab refreshes automatically —
 *    no manual reload hook.
 *
 *  - [AddAlarmViewModel], [AddAppointmentViewModel], and the four
 *    `Log*ViewModel`s are constructed inside their branches so
 *    every entry into the form gets a fresh instance. The form's
 *    local field state (`remember { mutableStateOf(...) }`) is
 *    recreated at the same time, so a save-then-add-another flow
 *    starts cleanly without any "reset" method.
 *
 *  - [AiInputViewModel] is hoisted to the graph level too, for a
 *    different reason: we want the chat transcript to survive the
 *    "type → parse → tap Edit → Add form → back" round-trip. A
 *    fresh VM per entry would wipe the conversation the moment
 *    the user opens the form to tweak one field.
 *
 * Repositories are hoisted **out** of the graph — [com.example.chatbot.App]
 * opens the SQLDelight database once per process and hands every
 * repo in here, so their query caches and the underlying SQLite
 * connection survive every nav transition.
 *
 * ### AI wiring
 *
 * The unified [HealthParserRepository] is passed in from
 * [com.example.chatbot.App] so its `HttpClient` is built exactly
 * once per Activity/scene. The screen is a pure consumer — it gets
 * four callbacks (medication confirm/edit + appointment
 * confirm/edit) and routes each to the right form. Tracker-intent
 * callbacks land in Phase 6 and will reuse the same pattern.
 */
@Composable
fun MediAlarmNavGraph(
    parser: HealthParserRepository,
    medicationRepository: MedicationAlarmRepository,
    appointmentRepository: AppointmentRepository,
    trackerRepository: TrackerRepository,
) {
    val navController = rememberMediAlarmNavController()
    val saveableStateHolder = rememberSaveableStateHolder()

    val homeViewModel = remember(medicationRepository, appointmentRepository) {
        HomeViewModel(medicationRepository, appointmentRepository)
    }
    val trackerTabViewModel = remember(trackerRepository) {
        TrackerTabViewModel(trackerRepository)
    }
    val aiInputViewModel = remember(parser, trackerRepository) {
        AiInputViewModel(parser, trackerRepository)
    }

    val current = navController.current
    saveableStateHolder.SaveableStateProvider(key = screenKey(current)) {
        when (current) {
            Screen.Home -> HomeScreen(
                viewModel = homeViewModel,
                onAddViaAi = { navController.navigate(Screen.AiInput) },
                onAddManually = { navController.navigate(Screen.AddAlarm()) },
                onSeeAllSchedule = { navController.navigate(Screen.Schedule) },
                onOpenSettings = { navController.navigate(Screen.Settings) },
                onBottomNav = { route -> handleBottomNav(navController, route) },
            )

            is Screen.AddAlarm -> {
                val addViewModel = remember(medicationRepository) {
                    AddAlarmViewModel(medicationRepository)
                }
                AddAlarmScreen(
                    viewModel = addViewModel,
                    prefill = current.prefill,
                    onSaved = {
                        navController.navigateToRoot(Screen.Home)
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            is Screen.AddAppointment -> {
                val addViewModel = remember(appointmentRepository) {
                    AddAppointmentViewModel(appointmentRepository)
                }
                AddAppointmentScreen(
                    viewModel = addViewModel,
                    prefill = current.prefill,
                    onSaved = { navController.navigateToRoot(Screen.Home) },
                    onBack = { navController.popBackStack() },
                )
            }

            Screen.AiInput -> AiInputScreen(
                viewModel = aiInputViewModel,
                onConfirmMedication = { prefill ->
                    navigateToPrefilledMedication(navController, prefill)
                },
                onEditMedication = { prefill ->
                    navigateToPrefilledMedication(navController, prefill)
                },
                onConfirmAppointment = { prefill ->
                    navigateToPrefilledAppointment(navController, prefill)
                },
                onEditAppointment = { prefill ->
                    navigateToPrefilledAppointment(navController, prefill)
                },
                onBack = { navController.popBackStack() },
            )

            Screen.MedicationsList -> PlaceholderScreen(title = "Medications")

            Screen.Schedule -> {
                val scheduleViewModel = remember(appointmentRepository) {
                    ScheduleViewModel(appointmentRepository)
                }
                ScheduleScreen(
                    viewModel = scheduleViewModel,
                    onBack = { navController.popBackStack() },
                    onBottomNav = { route -> handleBottomNav(navController, route) },
                )
            }

            Screen.Trackers -> TrackerTabScreen(
                viewModel = trackerTabViewModel,
                onStartLog = { kind -> navController.navigate(kind.freshLogScreen()) },
                onEditEntry = { entry -> navController.navigate(entry.editScreen()) },
                onAddViaAi = { navController.navigate(Screen.AiInput) },
                onBottomNav = { route -> handleBottomNav(navController, route) },
            )

            is Screen.LogPain -> {
                val vm = remember(trackerRepository) { LogPainViewModel(trackerRepository) }
                LogPainScreen(
                    viewModel = vm,
                    prefill = current.prefill,
                    onDone = { navController.navigateToRoot(Screen.Trackers) },
                    onBack = { navController.popBackStack() },
                )
            }

            is Screen.LogStiffness -> {
                val vm = remember(trackerRepository) { LogStiffnessViewModel(trackerRepository) }
                LogStiffnessScreen(
                    viewModel = vm,
                    prefill = current.prefill,
                    onDone = { navController.navigateToRoot(Screen.Trackers) },
                    onBack = { navController.popBackStack() },
                )
            }

            is Screen.LogActivity -> {
                val vm = remember(trackerRepository) { LogActivityViewModel(trackerRepository) }
                LogActivityScreen(
                    viewModel = vm,
                    prefill = current.prefill,
                    onDone = { navController.navigateToRoot(Screen.Trackers) },
                    onBack = { navController.popBackStack() },
                )
            }

            is Screen.LogSleep -> {
                val vm = remember(trackerRepository) { LogSleepViewModel(trackerRepository) }
                LogSleepScreen(
                    viewModel = vm,
                    prefill = current.prefill,
                    onDone = { navController.navigateToRoot(Screen.Trackers) },
                    onBack = { navController.popBackStack() },
                )
            }

            Screen.Settings -> PlaceholderScreen(title = "Settings")
        }
    }
}

private fun handleBottomNav(controller: MediAlarmNavController, route: String) {
    val target = when (route) {
        "home" -> Screen.Home
        "meds" -> Screen.MedicationsList
        "schedule" -> Screen.Schedule
        "trackers" -> Screen.Trackers
        else -> return
    }
    // Bottom nav should not stack — tapping twice shouldn't grow
    // the back-stack indefinitely. Go to the target as a fresh
    // root.
    controller.navigateToRoot(target)
}

/**
 * Empty-prefill destination for a given tracker kind. Used by the
 * Trackers tab's card-grid taps (no data to carry, just "start
 * logging this kind fresh").
 */
private fun TrackerKind.freshLogScreen(): Screen = when (this) {
    TrackerKind.PAIN -> Screen.LogPain()
    TrackerKind.STIFFNESS -> Screen.LogStiffness()
    TrackerKind.ACTIVITY -> Screen.LogActivity()
    TrackerKind.SLEEP -> Screen.LogSleep()
}

/**
 * Edit-prefill destination for an existing [TrackerEntry]. Copies
 * every field onto the matching `*Prefill` with `editingId` set, so
 * the log form opens in edit mode with the existing values loaded
 * and a Delete button wired. The `originalText` is deliberately
 * blank — there's no AI transcript to show on an edit, only the
 * entry's own data.
 */
private fun TrackerEntry.editScreen(): Screen = when (this) {
    is TrackerEntry.Pain -> Screen.LogPain(
        prefill = PainPrefill(
            editingId = entry.id,
            location = entry.location,
            type = entry.type,
            intensity = entry.intensity,
            notes = entry.notes,
        ),
    )
    is TrackerEntry.Stiffness -> Screen.LogStiffness(
        prefill = StiffnessPrefill(
            editingId = entry.id,
            location = entry.location,
            movementAbility = entry.movementAbility,
            notes = entry.notes,
        ),
    )
    is TrackerEntry.Activity -> Screen.LogActivity(
        prefill = ActivityPrefill(
            editingId = entry.id,
            kind = entry.kind,
            distanceKm = entry.distanceKm,
            durationMinutes = entry.durationMinutes,
            sessions = entry.sessions,
            notes = entry.notes,
        ),
    )
    is TrackerEntry.Sleep -> Screen.LogSleep(
        prefill = SleepPrefill(
            editingId = entry.id,
            duration = entry.duration,
            quality = entry.quality,
            notes = entry.notes,
        ),
    )
}

/**
 * Carry a parser-produced [MedicationAlarmPrefill] into the
 * medication form. Both "Confirm & Save" and "Edit" take the same
 * path — the form screen itself handles whether the banner shows
 * "AI filled this in" or "Review & Save" based on prefill
 * presence.
 */
private fun navigateToPrefilledMedication(
    controller: MediAlarmNavController,
    prefill: MedicationAlarmPrefill,
) {
    controller.navigate(Screen.AddAlarm(prefill = prefill))
}

/** Appointment twin of [navigateToPrefilledMedication]. */
private fun navigateToPrefilledAppointment(
    controller: MediAlarmNavController,
    prefill: AppointmentPrefill,
) {
    controller.navigate(Screen.AddAppointment(prefill = prefill))
}

/** Stable per-screen key so the `SaveableStateProvider` can cache
 *  state across navigation. For the Add and Log destinations we
 *  intentionally don't include the prefill — we want every "edit
 *  this parsed item" entry to reset form state. */
private fun screenKey(screen: Screen): String = when (screen) {
    Screen.Home -> "home"
    is Screen.AddAlarm -> "add_alarm"
    is Screen.AddAppointment -> "add_appointment"
    Screen.AiInput -> "ai_input"
    Screen.MedicationsList -> "medications"
    Screen.Schedule -> "schedule"
    Screen.Trackers -> "trackers"
    is Screen.LogPain -> "log_pain"
    is Screen.LogStiffness -> "log_stiffness"
    is Screen.LogActivity -> "log_activity"
    is Screen.LogSleep -> "log_sleep"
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
