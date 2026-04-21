package com.example.chatbot.medication.data.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.example.chatbot.medication.db.MediAlarmDatabase

/**
 * iOS actual for [DatabaseDriverFactory].
 *
 * Wraps [NativeSqliteDriver], which talks to the system
 * `sqlite3.dylib` via SQLighter's Objective-C bindings. The driver
 * places `medialarm.db` in the app sandbox's default database
 * directory (under `<Application_Home>/Library/`), so it's
 * automatically backed up with the rest of the app state and wiped
 * on uninstall — matching the Android "private app storage"
 * lifetime semantics.
 *
 * Unlike Android, no [android.content.Context]-equivalent is needed
 * — iOS sandboxing gives every process its own filesystem root.
 */
actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver =
        NativeSqliteDriver(
            schema = MediAlarmDatabase.Schema,
            name = "medialarm.db",
        )
}
