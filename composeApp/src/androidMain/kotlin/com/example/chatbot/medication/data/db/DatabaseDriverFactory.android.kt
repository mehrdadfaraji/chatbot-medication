package com.example.chatbot.medication.data.db

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.example.chatbot.medication.db.MediAlarmDatabase

/**
 * Android actual for [DatabaseDriverFactory].
 *
 * Opens a SQLite database file called `medialarm.db` in the app's
 * private database directory (standard Android location under
 * `/data/data/<package>/databases/`). The [AndroidSqliteDriver]
 * handles the schema callbacks — on first launch it invokes
 * `MediAlarmDatabase.Schema.create(driver)` to run every
 * `CREATE TABLE` statement; on subsequent launches it no-ops.
 *
 * The `context` is stored as the application [Context] at call time;
 * [MainActivity] hands over `this`, but the driver internally calls
 * `context.applicationContext` on the next line so holding an
 * Activity reference is safe. If we ever move to a background-only
 * open (e.g. from a notification worker) passing `applicationContext`
 * here makes no difference.
 */
actual class DatabaseDriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver =
        AndroidSqliteDriver(
            schema = MediAlarmDatabase.Schema,
            context = context,
            name = "medialarm.db",
        )
}
