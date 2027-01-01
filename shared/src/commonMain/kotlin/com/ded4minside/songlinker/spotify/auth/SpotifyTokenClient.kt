package com.ded4minside.songlinker.spotify.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SpotifyTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMillis: Long,
    val tokenType: String = "Bearer",
    val scope: String = ""
) {
    fun isExpired(nowEpochMillis: Long, safetyWindowMillis: Long = 60_000L): Boolean =
        expiresAtEpochMillis <= nowEpochMillis + safetyWindowMillis
}

object SpotifyTokenClient {
    suspend fun exchangeAuthorizationCode(clientId: String, code: String, verifier: String, nowEpochMillis: Long): SpotifyTokens {
        require(clientId.isNotBlank() && code.isNotBlank() && verifier.isNotBlank())
        return withContext(Dispatchers.IO) {
            requestSpotifyToken(mapOf(
                "grant_type" to "authorization_code",
                "client_id" to clientId,
                "code" to code,
                "redirect_uri" to SpotifyOAuth.REDIRECT_URI,
                "code_verifier" to verifier
            ), nowEpochMillis)
        }
    }

    suspend fun refresh(clientId: String, refreshToken: String, nowEpochMillis: Long): SpotifyTokens {
        require(clientId.isNotBlank() && refreshToken.isNotBlank())
        return withContext(Dispatchers.IO) {
            requestSpotifyToken(mapOf(
                "grant_type" to "refresh_token",
                "client_id" to clientId,
                "refresh_token" to refreshToken
            ), nowEpochMillis).copy(refreshToken = refreshToken)
        }
    }
}

internal expect suspend fun requestSpotifyToken(parameters: Map<String, String>, nowEpochMillis: Long): SpotifyTokens
