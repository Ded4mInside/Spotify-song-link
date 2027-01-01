package com.ded4minside.songlinker.spotify.auth

import android.content.Context

class AndroidSpotifyClientSettingsStorage(private val context: Context) : SpotifyClientSettingsStorage {
    private val preferences = context.applicationContext.getSharedPreferences("spotify-client-settings", Context.MODE_PRIVATE)
    override suspend fun readClientId(): String? = preferences.getString("client_id", null)
    override suspend fun writeClientId(clientId: String) {
        check(preferences.edit().putString("client_id", clientId).commit()) { "Could not save Spotify Client ID." }
    }
    override suspend fun savePendingAuthorization(state: String, verifier: String) =
        AndroidSpotifyTokenVault.savePending(context, state, verifier)
    override suspend fun readPendingAuthorization(): PendingSpotifyAuthorization? =
        AndroidSpotifyTokenVault.readPending(context)
    override suspend fun clearPendingAuthorization() =
        AndroidSpotifyTokenVault.clearPending(context)
    override suspend fun saveTokens(tokens: SpotifyTokens) = AndroidSpotifyTokenVault.save(context, tokens)
    override suspend fun readTokens(): SpotifyTokens? = AndroidSpotifyTokenVault.read(context)
    override suspend fun clearTokens() = AndroidSpotifyTokenVault.clear(context)
    override suspend fun readTheme(): String? = preferences.getString("theme", null)
    override suspend fun writeTheme(theme: String) {
        check(preferences.edit().putString("theme", theme).commit()) { "Could not save appearance preference." }
    }
    override suspend fun readPollingIntervalSeconds(): Int? = if (preferences.contains("poll_interval_seconds")) preferences.getInt("poll_interval_seconds", 5) else null
    override suspend fun writePollingIntervalSeconds(seconds: Int) {
        require(seconds in 5..30)
        check(preferences.edit().putInt("poll_interval_seconds", seconds).commit()) { "Could not save monitoring interval." }
    }
    override suspend fun readQueueAttemptTimes(): Map<String, Long> =
        preferences.getString("queue_attempt_times", null)
            ?.lineSequence()
            ?.mapNotNull { line ->
                val split = line.lastIndexOf('=')
                if (split <= 0) null else {
                    val timestamp = line.substring(split + 1).toLongOrNull()
                    if (timestamp == null || timestamp <= 0L) null
                    else line.substring(0, split) to timestamp
                }
            }
            ?.toMap()
            .orEmpty()

    override suspend fun writeQueueAttemptTimes(attempts: Map<String, Long>) {
        val encoded = attempts.entries.joinToString("\n") { "${it.key}=${it.value}" }
        check(preferences.edit().putString("queue_attempt_times", encoded).commit()) {
            "Could not save duplicate queue protection state."
        }
    }
}
