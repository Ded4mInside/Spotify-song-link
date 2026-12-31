package com.ded4minside.songlinker.spotify.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SpotifyOAuthTest {
    @Test
    fun createsValidPkceMaterial() {
        val first = SpotifyOAuth.createPkceChallenge()
        val second = SpotifyOAuth.createPkceChallenge()
        assertTrue(first.verifier.length in 43..128)
        assertTrue(first.challenge.matches(Regex("[A-Za-z0-9_-]+")))
        assertNotEquals(first.verifier, first.challenge)
        assertNotEquals(first.state, second.state)
    }

    @Test
    fun buildsAuthorizationUrlWithoutClientSecret() {
        val pkce = SpotifyOAuth.createPkceChallenge()
        val url = SpotifyOAuth.authorizationUrl("example-client-id", pkce)
        assertTrue(url.startsWith("https://accounts.spotify.com/authorize?"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("redirect_uri=songlinker%3A%2F%2Fspotify%2Fcallback"))
        assertFalse(url.contains("client_secret"))
    }

    @Test
    fun validatesOAuthState() {
        val state = SpotifyOAuth.createPkceChallenge().state
        assertTrue(SpotifyOAuth.validateCallbackState(state, state))
        assertFalse(SpotifyOAuth.validateCallbackState(state, "wrong"))
        assertFalse(SpotifyOAuth.validateCallbackState(state, null))
        assertFalse(SpotifyOAuth.validateCallbackState("", ""))
    }

    @Test
    fun rejectsBlankClientId() {
        val pkce = SpotifyOAuth.createPkceChallenge()
        val message = runCatching { SpotifyOAuth.authorizationUrl(" ", pkce) }.exceptionOrNull()?.message
        assertEquals("Spotify Client ID is required.", message)
    }
}
