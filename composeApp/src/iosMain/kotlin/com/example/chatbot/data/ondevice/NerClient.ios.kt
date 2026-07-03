package com.example.chatbot.data.ondevice

/**
 * iOS stub for [NerClient].
 *
 * Full iOS support requires:
 *   1. Add the `onnxruntime-objc` CocoaPod (already added to `iosApp/Podfile`).
 *   2. Create a Swift `NerBridgeImpl` class (similar to `GemmaLlmBridgeImpl`)
 *      that:
 *        a. Resolves `medical_ner_model.onnx` + `vocab.txt` from `Bundle.main`.
 *        b. Creates an `ORTSession` with `ORTSessionOptions`.
 *        c. Exposes a `func extractEntities(_ text: String) -> [[String: Any]]`
 *           method that Kotlin calls via `NerBridgeHolder`.
 *   3. Register the bridge from `iOSApp.init()`:
 *        `NerBridgeHolder.bridge = NerBridgeImpl()`
 *   4. Replace the stub body below with the real bridge call.
 *
 * Until the bridge is wired up, [isOnDeviceNerAvailable] returns `false`
 * and the app stays on the online (Groq) health-parser path — no crash,
 * no silent failure.
 */
actual class NerClient {
    actual fun extractEntities(text: String): List<NerEntity> = emptyList()
    actual fun close() {}
}

actual fun createNerClient(): NerClient = NerClient()
