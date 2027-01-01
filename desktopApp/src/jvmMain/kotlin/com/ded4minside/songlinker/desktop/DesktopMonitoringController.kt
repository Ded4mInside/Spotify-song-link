package com.ded4minside.songlinker.desktop

import com.ded4minside.songlinker.MonitoringController
import com.ded4minside.songlinker.domain.SongLinkRepository
import com.ded4minside.songlinker.spotify.SpotifyAutomationEngine
import com.ded4minside.songlinker.spotify.auth.SpotifyClientSettingsStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DesktopMonitoringController(
    repository: SongLinkRepository,
    private val settings: SpotifyClientSettingsStorage
) : MonitoringController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engine = SpotifyAutomationEngine(repository, settings, nowMillis = { System.currentTimeMillis() })
    @Volatile private var worker: Job? = null
    @Volatile override var statusMessage: String? = null
        private set

    override val isRunning: Boolean
        get() = worker?.isActive == true

    override fun start() {
        if (worker?.isActive == true) return
        statusMessage = "Connecting to Spotify playback…"
        worker = scope.launch {
            while (isActive) {
                try {
                    statusMessage = engine.pollOnce().statusMessage
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    statusMessage = "Connection issue · will retry automatically."
                }
                val intervalSeconds = (runCatching { settings.readPollingIntervalSeconds() }.getOrNull() ?: 5).coerceIn(5, 30)
                delay(intervalSeconds * 1_000L)
            }
        }
    }

    override fun stop() {
        worker?.cancel()
        worker = null
        statusMessage = null
    }

    fun shutdown() {
        stop()
        scope.cancel()
    }
}
