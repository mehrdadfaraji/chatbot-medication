package com.example.chatbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chatbot.data.connectivity.ConnectivityObserver
import com.example.chatbot.di.modelLoadStateOrReady
import com.example.chatbot.di.provideAiRouter
import com.example.chatbot.ui.ChatScreen
import com.example.chatbot.ui.ChatViewModel

@Composable
@Preview
fun App() {
    MaterialTheme {
        // A single set of `remember`s for the process-lifetime objects:
        //   - ConnectivityObserver registers one OS-level listener and
        //     publishes a StateFlow<Boolean> that both the router and
        //     the status chip read.
        //   - AiRouter bundles the online/offline AiRepository pair
        //     plus the connectivity state; the ViewModel treats it as
        //     just another AiRepository, so no chat logic knows about
        //     the switch.
        //   - modelLoadState is the same flow we had before, now
        //     transparently sourced from the router's offline branch.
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
