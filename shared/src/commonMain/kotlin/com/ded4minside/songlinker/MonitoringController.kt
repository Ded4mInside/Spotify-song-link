package com.ded4minside.songlinker

/**
 * Platform-owned monitoring lifecycle. Android uses a foreground service;
 * desktop keeps its worker alive independently of the Compose window.
 */
interface MonitoringController {
    val isRunning: Boolean get() = false
    /** Latest user-facing monitoring status, when available. */
    val statusMessage: String? get() = null
    val supportsBootStart: Boolean get() = false
    val startAtBootEnabled: Boolean get() = false
    fun setStartAtBootEnabled(enabled: Boolean) {
        throw UnsupportedOperationException("Starting at boot is unavailable.")
    }
    fun start()
    fun stop()
}
