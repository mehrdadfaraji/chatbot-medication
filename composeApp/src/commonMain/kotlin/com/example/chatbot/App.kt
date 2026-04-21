package com.example.chatbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chatbot.data.connectivity.ConnectivityObserver
import com.example.chatbot.di.modelLoadStateOrReady
import com.example.chatbot.di.provideAiRouter
import com.example.chatbot.di.provideMedicationParser
import com.example.chatbot.medication.ui.navigation.MediAlarmNavGraph
import com.example.chatbot.medication.ui.theme.MediAlarmTheme
import com.example.chatbot.ui.ChatScreen
import com.example.chatbot.ui.ChatViewModel

/**
 * App entry point.
 *
 * Phase 2 wires the medication-alarm UI as the root — the chat
 * feature built in v0.x still lives in the codebase (see
 * [ChatFeatureApp]) but isn't the default surface anymore. It's
 * preserved so the AI plumbing (Groq, on-device Gemma, AiRouter) can
 * be exercised end-to-end once Phase 4 routes the medication-alarm
 * AI parsing through the same router.
 */
@Composable
@Preview
fun App() {
    MediAlarmTheme {
        // Parser is hoisted here so its underlying HttpClient is
        // built exactly once per Activity / scene — switching
        // screens inside the nav graph never re-creates it.
        val parser = remember { provideMedicationParser() }
        MediAlarmNavGraph(parser = parser)
    }
}

/**
 * Original chatbot entry — kept callable so the existing ViewModel,
 * `AiRouter`, connectivity observer, and model-loading path don't bit-
 * rot while Phase 2 is under construction. Phase 4 will reuse this
 * plumbing: the medication-alarm AI parser calls through the router
 * (online Groq when connected, on-device Gemma otherwise) with the
 * exact same `sendMessage` surface the chat ViewModel uses today.
 */
@Composable
fun ChatFeatureApp() {
    MaterialTheme {
        val connectivity = remember { ConnectivityObserver() }
        val router = remember(connectivity) { provideAiRouter(connectivity) }
        val modelLoadState = remember(router) { router.modelLoadStateOrReady }

        ChatScreen(
            viewModel = viewModel(key = "chat-vm") {
                ChatViewModel(
                    repository = router,
                    modelLoadState = modelLoadState,
                    activeBackend = router.activeBackend,
                    backendPreference = router.preference,
                    onSetBackendPreference = router::setPreference,
                )
            },
        )
    }
}
