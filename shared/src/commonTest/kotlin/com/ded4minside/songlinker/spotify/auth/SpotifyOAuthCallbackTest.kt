package com.ded4minside.songlinker.spotify.auth

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpotifyOAuthCallbackTest {
    private class MemorySettings : SpotifyClientSettingsStorage {
        var clientId: String? = "test-client-id"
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

    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(value: Result<T>) { result = value }
        })
        return checkNotNull(result).getOrThrow()
    }

    @Test
    fun rejectsCallbackForUnexpectedUri() {
        val settings = MemorySettings()
        runSuspend {
            settings.savePendingAuthorization("state-1", "verifier")
            val result = SpotifyOAuthCallback.handle(
                "https://example.com/callback?state=state-1&code=abc",
                settings,
                1_000L
            )
            assertIs<SpotifyCallbackResult.Failed>(result)
            assertEquals("state-1", settings.pending?.state)
            assertNull(settings.tokens)
        }
    }

    @Test
    fun clearsPendingAuthorizationWhenStateDoesNotMatch() {
        val settings = MemorySettings()
        runSuspend {
            settings.savePendingAuthorization("expected-state", "verifier")
            val result = SpotifyOAuthCallback.handle(
                "${SpotifyOAuth.REDIRECT_URI}?state=wrong-state&code=authorization-code",
                settings,
                1_000L
            )
            assertIs<SpotifyCallbackResult.Failed>(result)
            assertNull(settings.pending)
            assertNull(settings.tokens)
        }
    }

    @Test
    fun handlesUserDenialWithoutExchangingTokens() {
        val settings = MemorySettings()
        runSuspend {
            settings.savePendingAuthorization("state-1", "verifier")
            val result = SpotifyOAuthCallback.handle(
                "${SpotifyOAuth.REDIRECT_URI}?state=state-1&error=access_denied",
                settings,
                1_000L
            )
            assertIs<SpotifyCallbackResult.Failed>(result)
            assertTrue((result as SpotifyCallbackResult.Failed).message.contains("access_denied"))
            assertNull(settings.pending)
            assertNull(settings.tokens)
        }
    }
}
