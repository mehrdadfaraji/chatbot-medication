import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    init() {
        // Register the Swift-side MediaPipe wrapper into the
        // Kotlin framework before any Compose view is created, so
        // provideAiRepository() on the KMP side sees isOnDeviceAvailable()
        // == true and picks the on-device path. If the model is missing
        // from the bundle we skip registration and the app gracefully
        // falls back to Groq (or Fake) instead of crashing here.
        registerGemmaBridgeIfPossible()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }

    private func registerGemmaBridgeIfPossible() {
        // Look for any .bin the Run Script phase dropped into the app
        // bundle. The filename stays in sync with what the Android
        // build uses (see `composeApp/build.gradle.kts`); we don't
        // hard-code it here because the user may swap CPU/GPU variants
        // without touching iOS code.
        let fm = FileManager.default
        guard let resourcePath = Bundle.main.resourcePath else { return }
        let binFiles = (try? fm.contentsOfDirectory(atPath: resourcePath))?
            .filter { $0.hasSuffix(".bin") } ?? []

        guard let modelFile = binFiles.first else {
            NSLog("[Gemma] No .bin found in app bundle; using cloud fallback.")
            return
        }

        let modelPath = (resourcePath as NSString).appendingPathComponent(modelFile)
        NSLog("[Gemma] Registering bridge with model at \(modelPath)")
        let bridge = GemmaLlmBridgeImpl(modelPath: modelPath)
        GemmaBridgeHolder.shared.bridge = bridge
    }
}
