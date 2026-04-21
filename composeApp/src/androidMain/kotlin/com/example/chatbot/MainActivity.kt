package com.example.chatbot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.chatbot.medication.data.db.DatabaseDriverFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Construct the driver factory on the Activity, where the
        // `Context` needed by the AndroidSqliteDriver is naturally
        // available. Once passed into `App(...)` it's stored in a
        // `remember { }` so rotations and recompositions don't tear
        // the database connection down.
        val driverFactory = DatabaseDriverFactory(context = applicationContext)
        setContent {
            App(driverFactory = driverFactory)
        }
    }
}
