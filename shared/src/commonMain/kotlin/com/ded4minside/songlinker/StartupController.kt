package com.ded4minside.songlinker

/** Controls optional launch-at-sign-in integration supplied by the desktop host. */
interface StartupController {
    val isAvailable: Boolean
    fun isEnabled(): Boolean
    fun setEnabled(enabled: Boolean)
}
