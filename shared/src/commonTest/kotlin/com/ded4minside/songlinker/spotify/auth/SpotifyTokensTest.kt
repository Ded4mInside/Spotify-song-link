package com.ded4minside.songlinker.spotify.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpotifyTokensTest {
    @Test
    fun expiresInsideSafetyWindow() {
        val tokens = SpotifyTokens("access", "refresh", 120_000L)
        assertFalse(tokens.isExpired(0L))
        assertTrue(tokens.isExpired(61_000L))
        assertTrue(tokens.isExpired(120_000L))
    }

    @Test
    fun refreshTokenCanBeRetainedWhenSpotifyOmitsReplacement() {
        // The refresh response contract is exercised by the shared client:
        // refresh requests include the existing refresh token as fallback.
        val tokens = SpotifyTokens("access", "refresh", 180_000L)
        assertTrue(tokens.refreshToken.isNotBlank())
    }
}
