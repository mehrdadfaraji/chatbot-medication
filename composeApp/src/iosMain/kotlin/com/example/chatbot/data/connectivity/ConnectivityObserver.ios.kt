package com.example.chatbot.data.connectivity

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_queue_create

/**
 * iOS implementation backed by Apple's `NWPathMonitor` C API from the
 * `Network.framework`.
 *
 * We go through the C-style `nw_path_monitor_*` entry points rather
 * than the Swift `NWPathMonitor` class because only the C API is
 * visible to Kotlin/Native through `platform.Network.*` — Swift-only
 * types don't bridge.
 *
 * Ownership:
 *  - `nw_path_monitor_create()` returns a retained reference; we hold
 *    it in [monitor] for the observer's lifetime.
 *  - Callbacks fire on [queue]; the Kotlin/Native new memory model
 *    lets us update [MutableStateFlow] from any thread safely.
 *  - [cancel] is exposed for symmetry but we never call it from the
 *    app (the observer lives as long as the process).
 *
 * ### Path semantics
 *
 * `nw_path_status_satisfied` ⇒ a usable interface is available (wifi,
 * cellular, wired). The other values (`unsatisfied`,
 * `satisfiable`, `invalid`) all mean "no route right now," which is
 * what the router treats as offline.
 *
 * There is no public captive-portal validation bit on iOS — if a hotel
 * wifi answers but Groq times out, the Ktor call will fail and the
 * user will see the error banner, exactly like on Android before
 * validation lands.
 */
@OptIn(ExperimentalForeignApi::class)
actual class ConnectivityObserver actual constructor() {

    private val monitor = nw_path_monitor_create()
    private val queue = dispatch_queue_create(
        "com.example.chatbot.connectivity",
        null,
    )

    // Starts pessimistic: we only flip to `true` once NWPathMonitor's
    // first update_handler fires with a satisfied path. That handler
    // runs ~immediately after `start`, so the UI never lingers on
    // "Offline" unless the device really is.
    private val _isOnline = MutableStateFlow(false)
    actual val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    init {
        nw_path_monitor_set_update_handler(monitor) { path ->
            val status = nw_path_get_status(path)
            _isOnline.value = status == nw_path_status_satisfied
        }
        nw_path_monitor_set_queue(monitor, queue)
        nw_path_monitor_start(monitor)
    }

    /** Stop observing. Not called in normal app use. */
    fun cancel() {
        nw_path_monitor_cancel(monitor)
    }
}
