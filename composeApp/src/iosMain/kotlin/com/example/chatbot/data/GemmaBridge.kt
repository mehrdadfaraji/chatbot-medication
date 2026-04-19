package com.example.chatbot.data

/**
 * Obj-C-facing contract that a Swift-side MediaPipe wrapper implements.
 *
 * The KMP framework can't cinterop against iosApp's Swift code (iosApp
 * depends on the framework, not the other way around). Instead, we
 * expose this Kotlin interface in the generated Obj-C header — Kotlin
 * auto-translates non-sealed interfaces to `@protocol`s — and the iOS
 * app's Swift side conforms to it and hands us an instance at startup
 * via [GemmaBridgeHolder].
 *
 * All callbacks are plain Kotlin function types, which Kotlin/Native
 * emits as Obj-C blocks that Swift can provide as closures. We use a
 * [String] for errors instead of [Throwable] because Swift can't
 * construct a `KotlinThrowable` and [NSError] round-tripping is noisy;
 * the Kotlin side re-wraps the message into a real exception.
 */
interface GemmaBridge {
    /**
     * `true` once the underlying MediaPipe engine has finished loading
     * and is ready to serve requests. Used to decide whether to show
     * the "Loading Gemma…" banner in the UI.
     */
    val isReady: Boolean

    /**
     * Register callbacks for the end of the async MediaPipe warm-up.
     *
     * Swift constructs the bridge synchronously at app startup and
     * dispatches the 2-5s `LlmInference(options:)` call onto a
     * background queue. The iOS [OnDeviceRepository] subscribes here
     * so it can flip [ModelLoadState] from `Loading` → `Ready` / `Failed`
     * without any polling.
     *
     * If warm-up has already completed before this call, the matching
     * callback fires immediately on the calling thread. Otherwise it
     * fires once the load finishes; subsequent calls replace the
     * previous listener.
     */
    fun addReadyListener(
        onReady: () -> Unit,
        onError: (String) -> Unit,
    )

    /**
     * Stream a response to [prompt] token-by-token.
     *
     * Invokes [onToken] zero or more times with whatever MediaPipe
     * hands back (cumulative or incremental — the caller de-duplicates),
     * then exactly one of [onDone] or [onError]. Calls are not
     * guaranteed to arrive on the main thread.
     */
    fun generate(
        prompt: String,
        onToken: (String) -> Unit,
        onDone: () -> Unit,
        onError: (String) -> Unit,
    )

    /** Cancel an in-flight [generate]. No-op if nothing is running. */
    fun cancel()
}

/**
 * Handoff point from Swift to Kotlin/Native. iosApp sets this once at
 * startup after constructing a [GemmaBridge] backed by MediaPipe's
 * `LlmInference`. The iOS [com.example.chatbot.data.OnDeviceRepository]
 * reads from it on demand.
 */
object GemmaBridgeHolder {
    // Plain `var` — set exactly once from Swift at app startup, read
    // from Kotlin/Native thereafter. Kotlin/Native's new memory model
    // (default since 1.7.20) lets this cross threads without any
    // explicit volatile; `@Volatile` isn't available in iosMain anyway.
    var bridge: GemmaBridge? = null
}
