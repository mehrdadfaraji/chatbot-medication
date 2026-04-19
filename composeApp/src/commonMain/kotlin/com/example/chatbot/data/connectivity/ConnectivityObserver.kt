package com.example.chatbot.data.connectivity

import kotlinx.coroutines.flow.StateFlow

/**
 * Observes the device's current network reachability and exposes it as
 * a [StateFlow] so multiple collectors (the AI router, the status chip,
 * a ViewModel) can share a single OS-level listener.
 *
 * This is deliberately a simple **expect class** with a zero-argument
 * constructor — the platform actuals wire themselves up to
 * `ConnectivityManager.NetworkCallback` (Android) or `NWPathMonitor`
 * (iOS) in their `init` blocks and keep the listener alive for the
 * observer's lifetime. App.kt constructs a single instance, so that
 * lifetime is "the whole process", which matches the OS listener APIs.
 *
 * ### Semantics of [isOnline]
 *
 *  - `true`  — the device has at least one active, validated network
 *              interface with internet capability. This is the signal
 *              the router uses to route the next turn to Groq.
 *  - `false` — no internet. Covers airplane mode, no-signal, and the
 *              captive-portal-not-yet-authed case. Router falls back
 *              to on-device.
 *
 * The value is a *best-effort* reading of what the OS reports now; it
 * can race with the actual next request. That's fine — the router's
 * failure path in `sendMessage` already handles a Groq call that dies
 * mid-stream because wifi dropped between the check and the first
 * byte; the chip in the UI just corrects itself on the next event.
 *
 * ### Why an expect _class_ and not `expect fun observeConnectivity()`
 *
 * Both Android and iOS hold an OS-owned listener object (the
 * `NetworkCallback` / `NWPathMonitor`) that needs to be created and
 * cancelled as a pair. Wrapping that pair in a class is the cleanest
 * way to keep ownership obvious; a bare factory function would force
 * either `lateinit` state or a global.
 */
expect class ConnectivityObserver() {

    /**
     * Hot state: starts with the observer's best guess at the current
     * reachability, then updates whenever the OS reports a change.
     * Never completes — it's tied to the observer's lifetime, which
     * is the app process.
     */
    val isOnline: StateFlow<Boolean>
}
