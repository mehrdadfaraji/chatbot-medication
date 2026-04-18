package com.example.chatbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chatbot.di.modelLoadStateOrReady
import com.example.chatbot.di.provideAiRepository
import com.example.chatbot.ui.ChatScreen
import com.example.chatbot.ui.ChatViewModel

@Composable
@Preview
fun App() {
    MaterialTheme {
        // A single `remember` so the repository (and its underlying
        // native interpreter, for on-device) survives recompositions.
        // The ViewModel takes the already-constructed repo and its
        // model-load StateFlow — cloud repos get the constant-Ready
        // flow, on-device gets the real MediaPipe lifecycle.
        val repository = remember { provideAiRepository() }
        val modelLoadState = remember(repository) { repository.modelLoadStateOrReady }

        ChatScreen(
            viewModel = viewModel(key = "chat-vm") {
                ChatViewModel(
                    repository = repository,
                    modelLoadState = modelLoadState,
                )
            },
        )
    }
}
