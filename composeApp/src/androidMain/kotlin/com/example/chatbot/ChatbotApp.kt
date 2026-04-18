package com.example.chatbot

import android.app.Application
import com.example.chatbot.di.ApplicationContextHolder

/**
 * Custom Application subclass used exclusively to hand a valid
 * `Context` to code paths that live in commonMain — most importantly
 * the on-device `OnDeviceRepository`, which needs a Context to build
 * MediaPipe's `LlmInference`.
 *
 * No other work is done here; keep [onCreate] fast so cold-start
 * latency stays competitive with the zero-config baseline.
 */
class ChatbotApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApplicationContextHolder.init(this)
    }
}
