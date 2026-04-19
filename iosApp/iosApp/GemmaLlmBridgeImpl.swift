import Foundation
import ComposeApp
import MediaPipeTasksGenAI

/// Swift side of the Kotlin-defined `GemmaBridge` protocol.
///
/// This is the *only* place in the iOS app that knows about
/// MediaPipe's `LlmInference`. Everything above it — `ChatViewModel`,
/// `OnDeviceRepository`, `AiRepository` — sees a shared Kotlin
/// contract and can't tell whether the model is running on-device or
/// via a cloud API.
///
/// ### Threading
///
/// The `LlmInference(options:)` initialiser reads ~1.3 GB of int4
/// weights and warms a compute graph; on a simulator that takes 3–8
/// seconds. We dispatch it onto a serial background queue and flip
/// `isReady` once the engine is constructed. The `generateResponseAsync`
/// callbacks are invoked on MediaPipe's own thread — the bridge
/// passes them straight through to Kotlin, which does its own
/// serialisation via a `Mutex`.
///
/// ### Error surface
///
/// We never throw across the bridge boundary: Swift can't construct a
/// `KotlinThrowable` and round-tripping an `NSError` into Kotlin-side
/// exceptions is lossy. Instead, every failure becomes a string passed
/// to `onError`, and the Kotlin side re-wraps that into a real
/// `RuntimeException` so the ViewModel's `try/catch` path works as
/// usual.
@objc public final class GemmaLlmBridgeImpl: NSObject, GemmaBridge {

    private enum LoadResult {
        case ready(LlmInference)
        case failed(String)
    }

    private let queue = DispatchQueue(
        label: "com.example.chatbot.gemma",
        qos: .userInitiated
    )

    private var inference: LlmInference?
    private var loadError: String?
    private var readyListeners: [(onReady: () -> Void, onError: (String) -> Void)] = []
    private let readyLock = NSLock()

    /// Track whether a generation is running so we can honour `cancel()`
    /// semantics even though MediaPipe 0.10.21 has no native cancel.
    private var isGenerating = false
    private var cancelRequested = false

    // MARK: - Init / lazy engine load

    /// - Parameters:
    ///   - modelPath: absolute filesystem path to the `.bin` file.
    ///   - maxTokens: generation budget; matches the Android default.
    @objc public init(modelPath: String, maxTokens: Int = 512) {
        super.init()
        queue.async { [weak self] in
            guard let self else { return }
            let result = Self.loadEngine(modelPath: modelPath, maxTokens: maxTokens)
            self.readyLock.lock()
            switch result {
            case .ready(let engine):
                self.inference = engine
            case .failed(let err):
                self.loadError = err
            }
            let listeners = self.readyListeners
            self.readyListeners.removeAll()
            self.readyLock.unlock()

            // Fire any Kotlin-side subscribers that arrived before
            // warm-up finished. Post to main to match what Kotlin's
            // Dispatchers.Main would expect — observers are free to
            // thread-hop from there.
            DispatchQueue.main.async {
                for l in listeners {
                    switch result {
                    case .ready: l.onReady()
                    case .failed(let err): l.onError(err)
                    }
                }
            }
        }
    }

    private static func loadEngine(
        modelPath: String,
        maxTokens: Int
    ) -> LoadResult {
        guard FileManager.default.fileExists(atPath: modelPath) else {
            return .failed(
                "Model file not found at \(modelPath). Make sure the " +
                "Xcode build copied model/*.bin into the app bundle."
            )
        }
        do {
            let options = LlmInference.Options(modelPath: modelPath)
            options.maxTokens = maxTokens
            let engine = try LlmInference(options: options)
            return .ready(engine)
        } catch {
            return .failed(
                "Failed to initialise MediaPipe Gemma: \(error.localizedDescription)"
            )
        }
    }

    // MARK: - GemmaBridge (called from Kotlin)

    public var isReady: Bool {
        readyLock.lock(); defer { readyLock.unlock() }
        return inference != nil
    }

    public func addReadyListener(
        onReady: @escaping () -> Void,
        onError: @escaping (String) -> Void
    ) {
        readyLock.lock()
        if let _ = inference {
            readyLock.unlock()
            onReady()
            return
        }
        if let err = loadError {
            readyLock.unlock()
            onError(err)
            return
        }
        readyListeners.append((onReady, onError))
        readyLock.unlock()
    }

    public func generate(
        prompt: String,
        onToken: @escaping (String) -> Void,
        onDone: @escaping () -> Void,
        onError: @escaping (String) -> Void
    ) {
        queue.async { [weak self] in
            guard let self else { return }

            self.readyLock.lock()
            let engine = self.inference
            let err = self.loadError
            self.readyLock.unlock()

            if let err = err {
                onError(err)
                return
            }
            guard let engine = engine else {
                onError("On-device engine not ready yet.")
                return
            }

            self.readyLock.lock()
            self.isGenerating = true
            self.cancelRequested = false
            self.readyLock.unlock()

            do {
                try engine.generateResponseAsync(
                    inputText: prompt,
                    progress: { [weak self] partial, streamErr in
                        guard let self else { return }
                        if let streamErr = streamErr {
                            onError(streamErr.localizedDescription)
                            return
                        }
                        // Respect cancel() by simply dropping tokens.
                        self.readyLock.lock()
                        let cancelled = self.cancelRequested
                        self.readyLock.unlock()
                        if cancelled { return }
                        if let text = partial, !text.isEmpty {
                            onToken(text)
                        }
                    },
                    completion: { [weak self] in
                        self?.readyLock.lock()
                        self?.isGenerating = false
                        self?.readyLock.unlock()
                        onDone()
                    }
                )
            } catch {
                self.readyLock.lock()
                self.isGenerating = false
                self.readyLock.unlock()
                onError("generateResponseAsync threw: \(error.localizedDescription)")
            }
        }
    }

    public func cancel() {
        readyLock.lock()
        cancelRequested = true
        readyLock.unlock()
        // MediaPipe 0.10.21 has no native cancel; dropping further
        // tokens on the bridge side is the best we can do without
        // tearing down the engine, which would also discard the
        // cached graph and force another multi-second reload.
    }
}
