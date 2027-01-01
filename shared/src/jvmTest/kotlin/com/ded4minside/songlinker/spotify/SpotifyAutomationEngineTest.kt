package com.ded4minside.songlinker.spotify

import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SongLinkRepository
import com.ded4minside.songlinker.domain.SpotifyTrack
import com.ded4minside.songlinker.spotify.auth.PendingSpotifyAuthorization
import com.ded4minside.songlinker.spotify.auth.SpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.SpotifyTokens
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SpotifyAutomationEngineTest {
    private val link = SongLink(
        id = "pair-1",
        primaryTrack = track("primary"),
        followUpTrack = track("follow-up"),
        createdAtEpochMillis = 1L
    )

    @Test
    fun doesNotRepeatSuccessfulQueueCommandWhileQueueViewCatchesUp() = runBlocking {
        var now = 100_000L
        val gateway = FakeGateway()
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)),
            FakeSettings(),
            { now },
            duplicateCooldownMillis = 30_000L,
            playback = gateway
        )

        assertEquals(listOf("follow-up"), engine.pollOnce().queuedTrackIds)
        assertEquals(emptyList(), engine.pollOnce().queuedTrackIds)
        assertEquals(1, gateway.added.size)

        now += 31_000L
        assertEquals(listOf("follow-up"), engine.pollOnce().queuedTrackIds)
        assertEquals(2, gateway.added.size)
    }

    @Test
    fun refreshesExpiredSessionAfterPlaybackEndpointReturnsUnauthorized(): Unit = runBlocking {
        val settings = FakeSettings()
        val gateway = FakeGateway().apply { failFirstSnapshotWith401 = true }
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)),
            settings,
            { 100_000L },
            playback = gateway,
            refreshTokens = { _, _, now ->
                SpotifyTokens("new-access", "new-refresh", now + 3_600_000L)
            }
        )

        val report = engine.pollOnce()
        assertEquals(listOf("old-access", "new-access"), gateway.snapshotTokens)
        assertEquals(listOf("new-access"), gateway.addedWithTokens)
        assertEquals("new-refresh", settings.savedTokens?.refreshToken)
        assertEquals(listOf("follow-up"), report.queuedTrackIds)
    }

    @Test
    fun refreshesSessionAndRetriesQueueWriteOnceAfterUnauthorized(): Unit = runBlocking {
        val settings = FakeSettings()
        val gateway = FakeGateway().apply {
            failNextAdd = SpotifyApiException(401, message = "unauthorized")
        }
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)),
            settings,
            { 100_000L },
            playback = gateway,
            refreshTokens = { _, _, now ->
                SpotifyTokens("new-access", "new-refresh", now + 3_600_000L)
            }
        )

        val report = engine.pollOnce()
        assertEquals(listOf("old-access", "new-access"), gateway.addedWithTokens)
        assertEquals("new-refresh", settings.savedTokens?.refreshToken)
        assertEquals(listOf("follow-up"), report.queuedTrackIds)
    }

    @Test
    fun ambiguousQueueTimeoutIsNotImmediatelyRetried(): Unit = runBlocking {
        val gateway = FakeGateway().apply { failNextAdd = IllegalStateException("socket timeout") }
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)),
            FakeSettings(),
            { 100_000L },
            duplicateCooldownMillis = 30_000L,
            playback = gateway
        )

        assertEquals(emptyList(), engine.pollOnce().queuedTrackIds)
        assertEquals(emptyList(), engine.pollOnce().queuedTrackIds)
        assertEquals(1, gateway.addAttempts)
    }

    @Test
    fun duplicateCooldownSurvivesEngineRestart(): Unit = runBlocking {
        val settings = FakeSettings()
        val firstGateway = FakeGateway().apply {
            failNextAdd = IllegalStateException("socket timeout")
        }
        val firstEngine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)), settings, { 100_000L },
            duplicateCooldownMillis = 30_000L, playback = firstGateway
        )
        firstEngine.pollOnce()
        assertEquals(1, firstGateway.addAttempts)

        val restartedGateway = FakeGateway()
        val restartedEngine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)), settings, { 101_000L },
            duplicateCooldownMillis = 30_000L, playback = restartedGateway
        )
        assertEquals(emptyList(), restartedEngine.pollOnce().queuedTrackIds)
        assertEquals(0, restartedGateway.addAttempts)
    }

    @Test
    fun honoursRetryAfterBeforePollingAgain(): Unit = runBlocking {
        var now = 100_000L
        val gateway = FakeGateway().apply {
            failNextAdd = SpotifyApiException(429, retryAfterSeconds = 10L, message = "rate limited")
        }
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)),
            FakeSettings(),
            { now },
            playback = gateway
        )

        assertEquals("rate limited", engine.pollOnce().statusMessage)
        assertEquals(1, gateway.snapshotCalls)
        assertEquals(0, gateway.added.size)
        now += 9_000L
        assertEquals(true, engine.pollOnce().statusMessage.contains("retrying in 1 seconds"))
        assertEquals(1, gateway.snapshotCalls)
        now += 1_000L
        assertEquals(listOf("follow-up"), engine.pollOnce().queuedTrackIds)
        assertEquals(2, gateway.snapshotCalls)
    }

    @Test
    fun backsOffTransientSpotifyServerFailures(): Unit = runBlocking {
        var now = 100_000L
        val gateway = FakeGateway().apply {
            failNextSnapshot = SpotifyApiException(503, message = "Spotify unavailable")
        }
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)), FakeSettings(), { now }, playback = gateway
        )

        assertEquals("Spotify unavailable", engine.pollOnce().statusMessage)
        assertEquals(1, gateway.snapshotCalls)
        now += 4_000L
        assertEquals(true, engine.pollOnce().statusMessage.contains("retrying in 1 seconds"))
        assertEquals(1, gateway.snapshotCalls)
        now += 1_000L
        assertEquals(listOf("follow-up"), engine.pollOnce().queuedTrackIds)
        assertEquals(2, gateway.snapshotCalls)
    }

    @Test
    fun doesNotQueueWhenPlaybackIsPaused() = runBlocking {
        val gateway = FakeGateway().apply {
            snapshot = SpotifyPlaybackSnapshot(
                com.ded4minside.songlinker.domain.PlaybackQueueSnapshot("primary", emptyList()),
                false,
                10L
            )
        }
        val engine = SpotifyAutomationEngine(
            FakeRepository(listOf(link)), FakeSettings(), { 100_000L }, playback = gateway
        )
        assertEquals("Playback is paused.", engine.pollOnce().statusMessage)
        assertEquals(emptyList(), gateway.added)
    }

    private fun track(id: String) = SpotifyTrack(id, "spotify:track:$id", id, listOf("Artist"))

    private class FakeRepository(private val links: List<SongLink>) : SongLinkRepository {
        override suspend fun getAll() = links
        override suspend fun getById(id: String) = links.firstOrNull { it.id == id }
        override suspend fun upsert(link: SongLink) = Unit
        override suspend fun delete(id: String) = Unit
    }

    private class FakeSettings : SpotifyClientSettingsStorage {
        private val tokens = SpotifyTokens("old-access", "old-refresh", Long.MAX_VALUE)
        var savedTokens: SpotifyTokens? = null
        private val queueAttempts = mutableMapOf<String, Long>()
        override suspend fun readClientId() = "client-id"
        override suspend fun writeClientId(clientId: String) = Unit
        override suspend fun savePendingAuthorization(state: String, verifier: String) = Unit
        override suspend fun readPendingAuthorization(): PendingSpotifyAuthorization? = null
        override suspend fun clearPendingAuthorization() = Unit
        override suspend fun saveTokens(tokens: SpotifyTokens) { savedTokens = tokens }
        override suspend fun readTokens() = tokens
        override suspend fun clearTokens() = Unit
        override suspend fun readQueueAttemptTimes() = queueAttempts.toMap()
        override suspend fun writeQueueAttemptTimes(attempts: Map<String, Long>) {
            queueAttempts.clear()
            queueAttempts.putAll(attempts)
        }
    }

    private class FakeGateway : SpotifyPlaybackGateway {
        var snapshot = SpotifyPlaybackSnapshot(
            com.ded4minside.songlinker.domain.PlaybackQueueSnapshot("primary", emptyList()),
            true,
            10L
        )
        val added = mutableListOf<String>()
        val addedWithTokens = mutableListOf<String>()
        val snapshotTokens = mutableListOf<String>()
        var snapshotCalls = 0
        var addAttempts = 0
        var failFirstSnapshotWith401 = false
        var failNextSnapshot: Exception? = null
        var failNextAdd: Exception? = null
        override suspend fun getSnapshot(accessToken: String): SpotifyPlaybackSnapshot? {
            snapshotCalls++
            snapshotTokens += accessToken
            if (failFirstSnapshotWith401) {
                failFirstSnapshotWith401 = false
                throw SpotifyApiException(401, message = "unauthorized")
            }
            failNextSnapshot?.let {
                failNextSnapshot = null
                throw it
            }
            return snapshot
        }
        override suspend fun addToQueue(accessToken: String, trackUri: String) {
            addAttempts++
            addedWithTokens += accessToken
            failNextAdd?.let {
                failNextAdd = null
                throw it
            }
            added += trackUri.substringAfterLast(':')
        }
    }
}
