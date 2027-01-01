package com.ded4minside.songlinker.spotify.auth

import kotlinx.coroutines.CancellationException

sealed interface SpotifyCallbackResult {
    data object Connected : SpotifyCallbackResult
    data class Failed(val message: String) : SpotifyCallbackResult
}

object SpotifyOAuthCallback {
    suspend fun handle(uri: String, storage: SpotifyClientSettingsStorage, nowEpochMillis: Long): SpotifyCallbackResult {
        val callback = runCatching { parseCallback(uri) }.getOrElse {
            return SpotifyCallbackResult.Failed("Spotify returned an invalid sign-in callback.")
        }
        val pending = storage.readPendingAuthorization()
            ?: return SpotifyCallbackResult.Failed("No Spotify sign-in was pending. Start Connect Spotify again.")
        if (!SpotifyOAuth.validateCallbackState(pending.state, callback["state"])) {
            storage.clearPendingAuthorization()
            return SpotifyCallbackResult.Failed("Spotify sign-in state did not match. Please try again.")
        }
        val error = callback["error"]
        if (error != null) {
            storage.clearPendingAuthorization()
            return SpotifyCallbackResult.Failed("Spotify authorization was not approved: $error")
        }
        val code = callback["code"]
            ?: return SpotifyCallbackResult.Failed("Spotify callback did not contain an authorization code.")
        val clientId = storage.readClientId()
            ?: return SpotifyCallbackResult.Failed("Spotify Client ID is missing.")
        return try {
            val tokens = SpotifyTokenClient.exchangeAuthorizationCode(clientId, code, pending.verifier, nowEpochMillis)
            storage.saveTokens(tokens)
            storage.clearPendingAuthorization()
            SpotifyCallbackResult.Connected
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SpotifyCallbackResult.Failed("Could not complete Spotify sign-in. Check your Client ID and redirect URI, then try again.")
        }
    }

    private fun parseCallback(uri: String): Map<String, String> {
        require(uri.substringBefore('?') == SpotifyOAuth.REDIRECT_URI)
        val query = uri.substringAfter('?', "")
        return query.split('&').filter { it.isNotEmpty() }.associate { part ->
            val key = decode(part.substringBefore('='))
            val value = decode(part.substringAfter('=', ""))
            key to value
        }
    }

    private fun decode(value: String): String {
        val bytes = ArrayList<Byte>()
        var index = 0
        while (index < value.length) {
            if (value[index] == '%' && index + 2 < value.length) {
                bytes.add(value.substring(index + 1, index + 3).toInt(16).toByte())
                index += 3
            } else {
                val encoded = value[index].toString().encodeToByteArray()
                encoded.forEach { bytes.add(it) }
                index++
            }
        }
        return bytes.toByteArray().decodeToString()
    }
}
