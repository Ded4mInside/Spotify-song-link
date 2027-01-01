package com.ded4minside.songlinker.spotify.auth

/** Stores only the public Spotify application Client ID, never a Client Secret. */
interface SpotifyClientSettingsStorage {
    suspend fun readClientId(): String?
    suspend fun writeClientId(clientId: String)
    suspend fun savePendingAuthorization(state: String, verifier: String)
    suspend fun readPendingAuthorization(): PendingSpotifyAuthorization?
    suspend fun clearPendingAuthorization()
    suspend fun saveTokens(tokens: SpotifyTokens)
    suspend fun readTokens(): SpotifyTokens?
    suspend fun clearTokens()
    suspend fun readTheme(): String? = null
    suspend fun writeTheme(theme: String) = Unit
    suspend fun readPollingIntervalSeconds(): Int? = null
    suspend fun writePollingIntervalSeconds(seconds: Int) = Unit
    suspend fun readQueueAttemptTimes(): Map<String, Long> = emptyMap()
    suspend fun writeQueueAttemptTimes(attempts: Map<String, Long>) = Unit
}

data class PendingSpotifyAuthorization(val state: String, val verifier: String)
