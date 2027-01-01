package com.ded4minside.songlinker.spotify

import com.ded4minside.songlinker.domain.QueuePlanner
import com.ded4minside.songlinker.domain.SongLinkRepository
import com.ded4minside.songlinker.spotify.auth.SpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.SpotifyTokenClient
import kotlinx.coroutines.CancellationException

data class AutomationPollReport(
    val currentTrackId: String? = null,
    val isPlaying: Boolean = false,
    val queuedTrackIds: List<String> = emptyList(),
    val statusMessage: String
)

/**
 * Performs one conservative poll. A short local cooldown prevents a successful
 * queue command from being repeated while Spotify's queue view catches up.
 * The queue is always re-read on the next poll; this is not an exactly-once API.
 */
class SpotifyAutomationEngine(
    private val repository: SongLinkRepository,
    private val settings: SpotifyClientSettingsStorage,
    private val nowMillis: () -> Long,
    private val planner: QueuePlanner = QueuePlanner(),
    private val duplicateCooldownMillis: Long = 30_000L,
    private val playback: SpotifyPlaybackGateway = SpotifyPlaybackClient
) {
    private val recentlyQueued = mutableMapOf<String, Long>()
    private var retryNotBeforeMillis = 0L

    suspend fun pollOnce(): AutomationPollReport {
        val startedAt = nowMillis()
        if (startedAt < retryNotBeforeMillis) {
            val seconds = ((retryNotBeforeMillis - startedAt) + 999L) / 1000L
            return AutomationPollReport(statusMessage = "Spotify rate limit · retrying in $seconds seconds.")
        }
        val clientId = settings.readClientId().orEmpty()
        if (clientId.isBlank()) return AutomationPollReport(statusMessage = "Add your Spotify Client ID in Settings.")
        val storedTokens = settings.readTokens()
            ?: return AutomationPollReport(statusMessage = "Connect Spotify in Settings.")
        val tokens = try {
            if (storedTokens.isExpired(nowMillis())) {
                SpotifyTokenClient.refresh(clientId, storedTokens.refreshToken, nowMillis())
                    .also { settings.saveTokens(it) }
            } else storedTokens
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return AutomationPollReport(statusMessage = error.message ?: "Could not refresh Spotify session.")
        }

        val snapshot = try {
            playback.getSnapshot(tokens.accessToken)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (error is SpotifyApiException && error.statusCode == 429) {
                retryNotBeforeMillis = nowMillis() + (error.retryAfterSeconds ?: 5L).coerceAtLeast(1L) * 1_000L
            }
            return AutomationPollReport(statusMessage = error.message ?: "Could not read Spotify playback.")
        } ?: return AutomationPollReport(statusMessage = "No Spotify track is currently playing.")

        val currentId = snapshot.queue.currentTrackId
        if (currentId == null) return AutomationPollReport(
            isPlaying = snapshot.isPlaying,
            statusMessage = "No track is currently playing."
        )
        if (!snapshot.isPlaying) return AutomationPollReport(
            currentTrackId = currentId,
            isPlaying = false,
            statusMessage = "Playback is paused."
        )

        val now = nowMillis()
        recentlyQueued.entries.removeAll { now - it.value >= duplicateCooldownMillis }
        val links = try { repository.getAll() } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return AutomationPollReport(currentId, true, statusMessage = "Could not load saved links.")
        }
        val candidates = planner.plan(snapshot.queue, links)
        val added = mutableListOf<String>()
        for (track in candidates) {
            val key = "${snapshot.playbackTimestamp ?: currentId}: ${track.id}"
            val lastAddedAt = recentlyQueued[key]
            if (lastAddedAt != null && now - lastAddedAt < duplicateCooldownMillis) continue
            try {
                playback.addToQueue(tokens.accessToken, track.uri)
                recentlyQueued[key] = now
                added += track.id
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error is SpotifyApiException && error.statusCode == 429) {
                    retryNotBeforeMillis = nowMillis() + (error.retryAfterSeconds ?: 5L).coerceAtLeast(1L) * 1_000L
                }
                return AutomationPollReport(
                    currentId, true, added,
                    error.message ?: "Could not add a follow-up track to Spotify's queue."
                )
            }
        }
        return AutomationPollReport(
            currentId,
            true,
            added,
            if (added.isEmpty()) "Monitoring · no queue changes needed." else "Added ${added.size} follow-up track(s) to Spotify's queue."
        )
    }
}
