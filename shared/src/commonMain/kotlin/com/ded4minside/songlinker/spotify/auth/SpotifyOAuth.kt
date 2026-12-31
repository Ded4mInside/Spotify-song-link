package com.ded4minside.songlinker.spotify.auth

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * PKCE material for Spotify's Authorization Code with PKCE flow.
 * The verifier and state must remain local and must never be logged.
 */
data class SpotifyPkceChallenge(
    val verifier: String,
    val challenge: String,
    val state: String
)

object SpotifyOAuth {
    const val AUTHORIZE_ENDPOINT = "https://accounts.spotify.com/authorize"
    const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
    const val REDIRECT_URI = "songlinker://spotify/callback"
    const val SCOPES = "user-read-playback-state user-modify-playback-state user-read-currently-playing"

    fun createPkceChallenge(): SpotifyPkceChallenge {
        val verifier = base64Url(secureRandomBytes(32))
        val state = base64Url(secureRandomBytes(32))
        val challenge = base64Url(sha256(verifier.encodeToByteArray()))
        return SpotifyPkceChallenge(verifier, challenge, state)
    }

    fun authorizationUrl(clientId: String, pkce: SpotifyPkceChallenge): String {
        require(clientId.isNotBlank()) { "Spotify Client ID is required." }
        return buildString {
            append(AUTHORIZE_ENDPOINT)
            append("?client_id=").append(urlEncode(clientId.trim()))
            append("&response_type=code")
            append("&redirect_uri=").append(urlEncode(REDIRECT_URI))
            append("&code_challenge_method=S256")
            append("&code_challenge=").append(urlEncode(pkce.challenge))
            append("&state=").append(urlEncode(pkce.state))
            append("&scope=").append(urlEncode(SCOPES))
        }
    }

    /** Rejects missing, altered, or unsolicited callbacks before exchanging a code. */
    fun validateCallbackState(expected: String, returned: String?): Boolean =
        expected.isNotBlank() && returned != null && constantTimeEquals(expected, returned)

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var difference = 0
        for (index in a.indices) difference = difference or (a[index].code xor b[index].code)
        return difference == 0
    }

    private fun urlEncode(value: String): String = buildString {
        for (byte in value.encodeToByteArray()) {
            val c = byte.toInt() and 0xff
            if ((c in 0x41..0x5a) || (c in 0x61..0x7a) || (c in 0x30..0x39) || c == 0x2d || c == 0x2e || c == 0x5f || c == 0x7e) {
                append(c.toChar())
            } else {
                append('%')
                append("0123456789ABCDEF"[c ushr 4])
                append("0123456789ABCDEF"[c and 15])
            }
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun base64Url(bytes: ByteArray): String =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)

    private expect fun secureRandomBytes(size: Int): ByteArray
    private expect fun sha256(input: ByteArray): ByteArray
}
