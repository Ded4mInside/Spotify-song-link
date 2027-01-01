package com.ded4minside.songlinker.spotify.auth

import kotlinx.coroutines.CancellationException

sealed interface SpotifyCallbackResult {
    data object Connected : SpotifyCallbackResult
    data class Failed(val message: String) : SpotifyCallbackResult
}

object SpotifyOAuthCallback {
    suspend fun handle(
        uri: String,
        storage: SpotifyClientSettingsStorage,
        nowEpochMillis: Long,
        exchangeCode: suspend (clientId: String, code: String, verifier: String, nowMillis: Long) -> SpotifyTokens =
            { clientId, code, verifier, now ->
                SpotifyTokenClient.exchangeAuthorizationCode(clientId, code, verifier, now)
            }
    ): SpotifyCallbackResult {
        val callback = try {
            parseCallback(uri)
        } catch (_: Exception) {
            return SpotifyCallbackResult.Failed("Spotify returned an invalid sign-in callback.")
        }

        val pending = try {
            storage.readPendingAuthorization()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return SpotifyCallbackResult.Failed("Could not read the pending Spotify sign-in. Please try again.")
        } ?: return SpotifyCallbackResult.Failed("No Spotify sign-in was pending. Start Connect Spotify again.")

        if (!SpotifyOAuth.validateCallbackState(pending.state, callback["state"])) {
            clearPendingSafely(storage)
            return SpotifyCallbackResult.Failed("Spotify sign-in state did not match. Please try again.")
        }

        val error = callback["error"]
        if (error != null) {
            clearPendingSafely(storage)
            return SpotifyCallbackResult.Failed("Spotify authorization was not approved: $error")
        }

        val code = callback["code"]
        if (code.isNullOrBlank()) {
            clearPendingSafely(storage)
            return SpotifyCallbackResult.Failed("Spotify callback did not contain an authorization code.")
        }

        val clientId = try {
            storage.readClientId()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            clearPendingSafely(storage)
            return SpotifyCallbackResult.Failed("Could not read the Spotify Client ID. Check Settings and try again.")
        }
        if (clientId.isNullOrBlank()) {
            clearPendingSafely(storage)
            return SpotifyCallbackResult.Failed("Spotify Client ID is missing.")
        }

        return try {
            val tokens = exchangeCode(clientId, code, pending.verifier, nowEpochMillis)
            storage.saveTokens(tokens)
            storage.clearPendingAuthorization()
            SpotifyCallbackResult.Connected
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            clearPendingSafely(storage)
            SpotifyCallbackResult.Failed("Could not complete Spotify sign-in. Check your Client ID and redirect URI, then try again.")
        }
    }

    private suspend fun clearPendingSafely(storage: SpotifyClientSettingsStorage) {
        try {
            storage.clearPendingAuthorization()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A failed cleanup must not hide the original callback failure.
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
