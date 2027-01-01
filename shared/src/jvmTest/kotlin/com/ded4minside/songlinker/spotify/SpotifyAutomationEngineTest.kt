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
        private val tokens = SpotifyTokens("access", "refresh", Long.MAX_VALUE)
        override suspend fun readClientId() = "client-id"
        override suspend fun writeClientId(clientId: String) = Unit
        override suspend fun savePendingAuthorization(state: String, verifier: String) = Unit
        override suspend fun readPendingAuthorization(): PendingSpotifyAuthorization? = null
        override suspend fun clearPendingAuthorization() = Unit
        override suspend fun saveTokens(tokens: SpotifyTokens) = Unit
        override suspend fun readTokens() = tokens
        override suspend fun clearTokens() = Unit
    }

    private class FakeGateway : SpotifyPlaybackGateway {
        var snapshot = SpotifyPlaybackSnapshot(
            com.ded4minside.songlinker.domain.PlaybackQueueSnapshot("primary", emptyList()),
            true,
            10L
        )
        val added = mutableListOf<String>()
        override suspend fun getSnapshot(accessToken: String) = snapshot
        override suspend fun addToQueue(accessToken: String, trackUri: String) {
            added += trackUri.substringAfterLast(':')
        }
    }
}
