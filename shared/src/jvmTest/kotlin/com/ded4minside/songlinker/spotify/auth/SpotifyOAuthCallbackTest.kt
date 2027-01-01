package com.ded4minside.songlinker.spotify.auth

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SpotifyOAuthCallbackTest {
    @Test
    fun rejectsCallbackWhenNoAuthorizationWasStarted(): Unit = runBlocking {
        val result = SpotifyOAuthCallback.handle(
            "${SpotifyOAuth.REDIRECT_URI}?code=abc&state=xyz",
            FakeSpotifySettings(),
            10_000L
        )
        assertIs<SpotifyCallbackResult.Failed>(result)
    }

    @Test
    fun rejectsMismatchedStateAndClearsPendingSession(): Unit = runBlocking {
        val storage = FakeSpotifySettings().apply {
            pending = PendingSpotifyAuthorization("expected-state", "verifier")
        }
        val result = SpotifyOAuthCallback.handle(
            "${SpotifyOAuth.REDIRECT_URI}?code=abc&state=wrong",
            storage,
            10_000L
        )
        assertEquals("Spotify sign-in state did not match. Please try again.", (result as SpotifyCallbackResult.Failed).message)
        assertEquals(null, storage.pending)
    }

    @Test
    fun rejectsCallbackForUnexpectedUriWithoutClearingPendingSession(): Unit = runBlocking {
        val storage = FakeSpotifySettings().apply {
            pending = PendingSpotifyAuthorization("state-1", "verifier")
        }
        val result = SpotifyOAuthCallback.handle(
            "https://example.com/callback?state=state-1&code=abc",
            storage,
            10_000L
        )
        assertIs<SpotifyCallbackResult.Failed>(result)
        assertEquals("state-1", storage.pending?.state)
        assertEquals(null, storage.tokens)
    }

    @Test
    fun handlesUserDenialWithoutExchangingTokens(): Unit = runBlocking {
        val storage = FakeSpotifySettings().apply {
            pending = PendingSpotifyAuthorization("state-1", "verifier")
        }
        val result = SpotifyOAuthCallback.handle(
            "${SpotifyOAuth.REDIRECT_URI}?state=state-1&error=access_denied",
            storage,
            10_000L
        )
        assertIs<SpotifyCallbackResult.Failed>(result)
        assertEquals(null, storage.pending)
        assertEquals(null, storage.tokens)
    }

    @Test
    fun exchangesCodeAndPersistsTokensAfterValidState(): Unit = runBlocking {
        val storage = FakeSpotifySettings().apply {
            pending = PendingSpotifyAuthorization("state-1", "verifier-1")
        }
        val expectedTokens = SpotifyTokens("access", "refresh", 3_610_000L)
        val result = SpotifyOAuthCallback.handle(
            "${SpotifyOAuth.REDIRECT_URI}?code=auth-code&state=state-1",
            storage,
            10_000L
        ) { clientId, code, verifier, now ->
            assertEquals("test-client", clientId)
            assertEquals("auth-code", code)
            assertEquals("verifier-1", verifier)
            assertEquals(10_000L, now)
            expectedTokens
        }

        assertEquals(SpotifyCallbackResult.Connected, result)
        assertEquals(expectedTokens, storage.tokens)
        assertEquals(null, storage.pending)
    }

    @Test
    fun clearsOneTimeAuthorizationAfterTokenExchangeFailure(): Unit = runBlocking {
        val storage = FakeSpotifySettings().apply {
            pending = PendingSpotifyAuthorization("state-1", "verifier-1")
        }
        val result = SpotifyOAuthCallback.handle(
            "${SpotifyOAuth.REDIRECT_URI}?code=auth-code&state=state-1",
            storage,
            10_000L
        ) { _, _, _, _ -> error("token endpoint unavailable") }

        assertIs<SpotifyCallbackResult.Failed>(result)
        assertEquals(null, storage.pending)
        assertEquals(null, storage.tokens)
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
