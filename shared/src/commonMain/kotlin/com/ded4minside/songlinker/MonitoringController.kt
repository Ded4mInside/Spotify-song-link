package com.ded4minside.songlinker

/**
 * Platform-owned monitoring lifecycle. Android uses a foreground service;
 * desktop keeps its worker alive independently of the Compose window.
 */
interface MonitoringController {
    val isRunning: Boolean get() = false
    fun start()
    fun stop()
}
