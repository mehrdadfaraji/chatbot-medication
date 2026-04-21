package com.example.chatbot.medication.data.db

import app.cash.sqldelight.db.SqlDriver

/**
 * Thin platform adapter that produces a configured [SqlDriver] the
 * [com.example.chatbot.medication.db.MediAlarmDatabase] can open on
 * top of.
 *
 * Why `expect class` rather than `expect fun`? Both Android and iOS
 * drivers need extra platform context at *construction* time — the
 * Android driver wants an `android.content.Context` to resolve the
 * app's database directory, and the iOS driver we build without
 * args, but may later take a `NSFileManager` override for test
 * isolation. A class lets each platform's actual declare whatever
 * constructor parameters it needs without leaking those types into
 * common.
 *
 * Lifetime: a single factory instance per process, created at the
 * Activity / `ComposeUIViewController` entry point and passed through
 * [com.example.chatbot.App]. [createDriver] is called once inside a
 * `remember { }` in App.kt so the SQLite file is opened once and
 * kept alive for the lifetime of the composition.
 */
expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}
