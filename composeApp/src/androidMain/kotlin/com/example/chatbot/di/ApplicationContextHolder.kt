package com.example.chatbot.di

import android.content.Context

/**
 * Thin process-scoped holder for the `Application` context so that code
 * in commonMain (via platform factories) can reach a `Context` without
 * having one plumbed through its constructors.
 *
 * Initialised once in [com.example.chatbot.ChatbotApp.onCreate]; the
 * reference is the Application, never an Activity, so it cannot leak.
 *
 * Intentionally package-private-ish: accessed by the Android-side
 * `createOnDeviceRepository` factory and nothing else.
 */
internal object ApplicationContextHolder {

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    /** Throws if called before [init] — which would indicate a wiring bug. */
    val context: Context
        get() = appContext
            ?: error(
                "ApplicationContextHolder was read before init(). Make sure " +
                    "ChatbotApp is registered in AndroidManifest.xml as the " +
                    "android:name of <application>."
            )
}
