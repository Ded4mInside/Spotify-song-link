package com.ded4minside.songlinker.spotify.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SpotifyOAuthCallbackTest {
    @Test
    fun rejectsCallbackWhenNoAuthorizationWasStarted() {
        val result = kotlinx.coroutines.runBlocking {
            SpotifyOAuthCallback.handle(
                "${SpotifyOAuth.REDIRECT_URI}?code=abc&state=xyz",
                FakeSpotifySettings(),
                10_000L
            )
        }
        assertIs<SpotifyCallbackResult.Failed>(result)
    }

    @Test
    fun rejectsMismatchedStateAndClearsPendingSession() {
        val storage = FakeSpotifySettings().apply {
            pending = PendingSpotifyAuthorization("expected-state", "verifier")
        }
        val result = kotlinx.coroutines.runBlocking {
            SpotifyOAuthCallback.handle(
                "${SpotifyOAuth.REDIRECT_URI}?code=abc&state=wrong",
                storage,
                10_000L
            )
        }
        assertEquals("Spotify sign-in state did not match. Please try again.", (result as SpotifyCallbackResult.Failed).message)
        assertEquals(null, storage.pending)
    }

    private class FakeSpotifySettings : SpotifyClientSettingsStorage {
        var clientId: String? = "test-client"
        var pending: PendingSpotifyAuthorization? = null
        var tokens: SpotifyTokens? = null
        override suspend fun readClientId() = clientId
        override suspend fun writeClientId(clientId: String) { this.clientId = clientId }
        override suspend fun savePendingAuthorization(state: String, verifier: String) {
            pending = PendingSpotifyAuthorization(state, verifier)
        }
        override suspend fun readPendingAuthorization() = pending
        override suspend fun clearPendingAuthorization() { pending = null }
        override suspend fun saveTokens(tokens: SpotifyTokens) { this.tokens = tokens }
        override suspend fun readTokens() = tokens
        override suspend fun clearTokens() { tokens = null }
    }
}
