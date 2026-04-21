package com.example.chatbot.medication.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Small, hand-rolled navigation controller sized for Phase 2's four
 * screens.
 *
 * Keeps a single mutable "current" screen backed by a [List] stack for
 * back navigation. Intentionally minimal — no transition specs, no
 * saved-state handle, no deep-link matching. When those become
 * necessary (notifications routing directly to a dose detail,
 * process-death survival) the call sites can stay the same while this
 * class is swapped for a `NavHostController` backed by
 * `navigation-compose`.
 *
 * Construct via [rememberMediAlarmNavController] inside a composable;
 * the controller is remembered across recomposition but not across
 * configuration changes (same limitation as `rememberSaveable`'s stand-
 * in until we need it).
 */
class MediAlarmNavController internal constructor(initial: Screen) {

    /**
     * The screen currently rendered. Changing it triggers recomposition
     * of [MediAlarmNavGraph]. Callers should prefer [navigate] and
     * [popBackStack] over setting this directly.
     */
    var current: Screen by mutableStateOf(initial)
        private set

    private val stack: ArrayDeque<Screen> = ArrayDeque()

    /** Whether a subsequent [popBackStack] would have anywhere to go. */
    val canGoBack: Boolean get() = stack.isNotEmpty()

    /**
     * Push the current screen onto the back-stack and make [target]
     * the new current screen.
     */
    fun navigate(target: Screen) {
        stack.addLast(current)
        current = target
    }

    /**
     * Pop the back-stack (if it's not empty) and return whether
     * anything was popped. Callers can use the return value to decide
     * whether to exit the app on a system-back press.
     */
    fun popBackStack(): Boolean {
        val previous = stack.removeLastOrNull() ?: return false
        current = previous
        return true
    }

    /**
     * Pop back to [target], or clear the stack and set [target] if it
     * isn't on the stack. Used by the bottom-nav taps so switching
     * tabs doesn't indefinitely stack history.
     */
    fun navigateToRoot(target: Screen) {
        stack.clear()
        current = target
    }
}

/** Preserves a [MediAlarmNavController] instance across recompositions. */
@Composable
fun rememberMediAlarmNavController(
    initial: Screen = Screen.Home,
): MediAlarmNavController = remember { MediAlarmNavController(initial) }
