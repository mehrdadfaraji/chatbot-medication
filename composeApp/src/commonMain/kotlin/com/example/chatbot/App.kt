package com.example.chatbot

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chatbot.di.provideAiRepository
import com.example.chatbot.ui.ChatScreen
import com.example.chatbot.ui.ChatViewModel

@Composable
@Preview
fun App() {
    MaterialTheme {
        // The only production wiring of the real backend. Swapping the
        // fake for a real repository was the whole point of the
        // AiRepository interface — no ViewModel or UI code changes.
        ChatScreen(
            viewModel = viewModel { ChatViewModel(provideAiRepository()) },
        )
    }
}
