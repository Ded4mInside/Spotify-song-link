package com.ded4minside.songlinker.spotify

import com.ded4minside.songlinker.domain.QueuePlanner
import com.ded4minside.songlinker.domain.SongLinkRepository
import com.ded4minside.songlinker.spotify.auth.SpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.SpotifyTokenClient
import com.ded4minside.songlinker.spotify.auth.SpotifyTokens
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
 * A cooldown is also recorded before a queue write: if the network fails after
 * Spotify accepted the command, an immediate retry could otherwise duplicate it.
 * This is deliberately at-most-one attempt per cooldown window, not exactly-once.
 */
class SpotifyAutomationEngine(
    private val repository: SongLinkRepository,
    private val settings: SpotifyClientSettingsStorage,
    private val nowMillis: () -> Long,
    private val planner: QueuePlanner = QueuePlanner(),
    private val duplicateCooldownMillis: Long = 30_000L,
    private val playback: SpotifyPlaybackGateway = SpotifyPlaybackClient,
    private val refreshTokens: suspend (clientId: String, refreshToken: String, nowMillis: Long) -> SpotifyTokens =
        { clientId, refreshToken, now -> SpotifyTokenClient.refresh(clientId, refreshToken, now) },
    val diagnostics: AutomationDiagnostics = AutomationDiagnostics()
) {
    private val recentlyQueued = mutableMapOf<String, Long>()
    private var retryNotBeforeMillis = 0L
    private var transientFailureCount = 0
    private var retryMessage = "Spotify is temporarily unavailable"
    private var attemptsLoaded = false

    suspend fun pollOnce(): AutomationPollReport {
        val startedAt = nowMillis()
        diagnostics.record(AutomationDiagnosticKind.POLL_STARTED, startedAt)
        if (startedAt < retryNotBeforeMillis) {
            val seconds = ((retryNotBeforeMillis - startedAt) + 999L) / 1000L
            return AutomationPollReport(statusMessage = "$retryMessage · retrying in $seconds seconds.")
        }

        if (!attemptsLoaded) {
            try {
                recentlyQueued.putAll(settings.readQueueAttemptTimes())
                attemptsLoaded = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return AutomationPollReport(statusMessage = "Could not restore duplicate queue protection state. No queue changes were sent.")
            }
        }
        val expiredAttempts = recentlyQueued.entries.removeAll { startedAt - it.value >= duplicateCooldownMillis }
        if (expiredAttempts) {
            try {
                settings.writeQueueAttemptTimes(recentlyQueued.toMap())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return AutomationPollReport(statusMessage = "Could not update duplicate queue protection state. No queue changes were sent.")
            }
        }

        val clientId: String
        var tokens: SpotifyTokens
        try {
            clientId = settings.readClientId().orEmpty()
            if (clientId.isBlank()) return AutomationPollReport(statusMessage = "Add your Spotify Client ID in Settings.")
            tokens = settings.readTokens()
                ?: return AutomationPollReport(statusMessage = "Connect Spotify in Settings.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return AutomationPollReport(statusMessage = "Could not read Spotify connection settings.")
        }

        suspend fun refreshSession(): SpotifyTokens {
            val refreshed = refreshTokens(clientId, tokens.refreshToken, nowMillis())
            settings.saveTokens(refreshed)
            return refreshed
        }

        if (tokens.isExpired(nowMillis())) {
            tokens = try {
                refreshSession()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                return AutomationPollReport(statusMessage = error.message ?: "Could not refresh Spotify session.")
            }
        }

        val snapshot = try {
            playback.getSnapshot(tokens.accessToken)
        } catch (error: SpotifyApiException) {
            if (error.statusCode != 401) {
                diagnostics.record(AutomationDiagnosticKind.PLAYBACK_FAILED, nowMillis())
                applyRateLimit(error)
                if (error.statusCode in 500..599) applyTransientBackoff()
                return AutomationPollReport(statusMessage = error.message ?: "Could not read Spotify playback.")
            }
            tokens = try {
                refreshSession()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (refreshError: Exception) {
                if (refreshError is CancellationException) throw refreshError
                return AutomationPollReport(statusMessage = refreshError.message ?: "Spotify sign-in expired. Reconnect in Settings.")
            }
            try {
                playback.getSnapshot(tokens.accessToken)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (retryError: Exception) {
                diagnostics.record(AutomationDiagnosticKind.PLAYBACK_FAILED, nowMillis())
                if (retryError is SpotifyApiException) {
                    applyRateLimit(retryError)
                    if (retryError.statusCode in 500..599) applyTransientBackoff()
                } else {
                    applyTransientBackoff()
                }
                return AutomationPollReport(statusMessage = retryError.message ?: "Could not read Spotify playback after refreshing the session.")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            diagnostics.record(AutomationDiagnosticKind.PLAYBACK_FAILED, nowMillis())
            applyTransientBackoff()
            return AutomationPollReport(statusMessage = error.message ?: "Could not read Spotify playback.")
        } ?: run {
            resetTransientBackoff()
            return AutomationPollReport(statusMessage = "No Spotify track is currently playing.")
        }

        val currentId = snapshot.queue.currentTrackId
        if (currentId == null) {
            resetTransientBackoff()
            return AutomationPollReport(isPlaying = snapshot.isPlaying, statusMessage = "No track is currently playing.")
        }
        if (!snapshot.isPlaying) {
            resetTransientBackoff()
            return AutomationPollReport(currentTrackId = currentId, isPlaying = false, statusMessage = "Playback is paused.")
        }

        val now = nowMillis()
        val links = try {
            repository.getAll()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return AutomationPollReport(currentId, true, statusMessage = "Could not load saved links.")
        }

        val candidates = planner.plan(snapshot.queue, links)
        val added = mutableListOf<String>()
        for (track in candidates) {
            val key = "$currentId:${track.id}"
            val lastAttemptAt = recentlyQueued[key]
            if (lastAttemptAt != null && now - lastAttemptAt < duplicateCooldownMillis) continue

            // Record before the remote side effect. A socket timeout is ambiguous:
            // Spotify may have enqueued the track even if the client saw no response.
            recentlyQueued[key] = now
            try {
                settings.writeQueueAttemptTimes(recentlyQueued.toMap())
            } catch (cancelled: CancellationException) {
                recentlyQueued.remove(key)
                throw cancelled
            } catch (_: Exception) {
                recentlyQueued.remove(key)
                return AutomationPollReport(
                    currentId, true, added,
                    "Could not save duplicate queue protection state. No queue changes were sent."
                )
            }
            try {
                playback.addToQueue(tokens.accessToken, track.uri)
                added += track.id
                diagnostics.record(AutomationDiagnosticKind.QUEUE_ADDED, nowMillis())
            } catch (error: SpotifyApiException) {
                if (error.statusCode == 401) {
                    try {
                        tokens = refreshSession()
                        playback.addToQueue(tokens.accessToken, track.uri)
                        added += track.id
                        diagnostics.record(AutomationDiagnosticKind.QUEUE_ADDED, nowMillis())
                        continue
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (retryError: Exception) {
                        diagnostics.record(AutomationDiagnosticKind.QUEUE_FAILED, nowMillis())
                        if (retryError is SpotifyApiException) {
                            applyRateLimit(retryError)
                            if (retryError.statusCode in 500..599) applyTransientBackoff()
                        } else {
                            applyTransientBackoff()
                        }
                        if (retryError is SpotifyApiException && (
                                retryError.statusCode == 429 ||
                                (retryError.statusCode in 400..499 && retryError.statusCode != 408)
                            )
                        ) {
                            recentlyQueued.remove(key)
                            persistAttemptsBestEffort()
                        }
                        return AutomationPollReport(
                            currentId, true, added,
                            retryError.message ?: "Could not add a follow-up track after refreshing Spotify."
                        )
                    }
                }
                diagnostics.record(AutomationDiagnosticKind.QUEUE_FAILED, nowMillis())
                applyRateLimit(error)
                if (error.statusCode in 500..599) applyTransientBackoff()
                if (error.statusCode == 429 || (error.statusCode in 400..499 && error.statusCode != 408)) {
                    recentlyQueued.remove(key)
                    persistAttemptsBestEffort()
                }
                return AutomationPollReport(currentId, true, added, error.message ?: "Could not add a follow-up track to Spotify's queue.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                diagnostics.record(AutomationDiagnosticKind.QUEUE_FAILED, nowMillis())
                applyTransientBackoff()
                // Unknown transport/server failures keep the cooldown to avoid
                // duplicating a queue command that Spotify may already have accepted.
                return AutomationPollReport(
                    currentId, true, added,
                    error.message ?: "Queue result is uncertain. Song Linker will verify again after the duplicate-protection cooldown."
                )
            }
        }

        resetTransientBackoff()
        return AutomationPollReport(
            currentId,
            true,
            added,
            if (added.isEmpty()) "Monitoring · no queue changes needed." else "Added ${added.size} follow-up track(s) to Spotify's queue."
        )
    }

    private fun applyTransientBackoff() {
        diagnostics.record(AutomationDiagnosticKind.TRANSIENT_BACKOFF, nowMillis())
        val seconds = when (transientFailureCount.coerceAtMost(4)) {
            0 -> 5L
            1 -> 10L
            2 -> 20L
            3 -> 40L
            else -> 60L
        }
        transientFailureCount = (transientFailureCount + 1).coerceAtMost(5)
        retryMessage = "Spotify is temporarily unavailable"
        retryNotBeforeMillis = nowMillis() + seconds * 1_000L
    }

    private fun resetTransientBackoff() {
        transientFailureCount = 0
        retryMessage = "Spotify is temporarily unavailable"
        retryNotBeforeMillis = 0L
    }

    private suspend fun persistAttemptsBestEffort() {
        try {
            settings.writeQueueAttemptTimes(recentlyQueued.toMap())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A stale persisted cooldown is safer than an immediate duplicate write.
        }
    }

    private fun applyRateLimit(error: SpotifyApiException) {
        if (error.statusCode == 429) {
            diagnostics.record(AutomationDiagnosticKind.RATE_LIMITED, nowMillis())
            retryMessage = "Spotify rate limit reached"
            retryNotBeforeMillis = nowMillis() + (error.retryAfterSeconds ?: 5L).coerceAtLeast(1L) * 1_000L
        }
    }
}
