package com.ded4minside.songlinker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ded4minside.songlinker.spotify.auth.AndroidSpotifyClientSettingsStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Starts monitoring after an ordinary reboot only with the user's opt-in. */
class MonitoringBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext
        val controller = AndroidMonitoringController(app)
        if (!controller.startAtBootEnabled) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = AndroidSpotifyClientSettingsStorage(app)
                if (controller.startAtBootEnabled &&
                    !settings.readClientId().isNullOrBlank() &&
                    settings.readTokens() != null
                ) {
                    // Android may still reject a background start under device policy.
                    controller.start()
                }
            } catch (_: Exception) {
                // Leave monitoring stopped if storage or the OS rejects startup.
            } finally {
                pending.finish()
            }
        }
    }
}
