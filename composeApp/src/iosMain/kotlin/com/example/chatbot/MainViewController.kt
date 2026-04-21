package com.example.chatbot

import androidx.compose.ui.window.ComposeUIViewController
import com.example.chatbot.medication.data.db.DatabaseDriverFactory

fun MainViewController() = ComposeUIViewController {
    // Unlike Android the iOS factory needs no platform context —
    // each app sandbox owns its own filesystem root, so the driver
    // just opens `medialarm.db` next to the app's other state.
    App(driverFactory = DatabaseDriverFactory())
}
