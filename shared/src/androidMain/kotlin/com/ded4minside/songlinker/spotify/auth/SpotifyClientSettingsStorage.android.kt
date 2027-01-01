package com.ded4minside.songlinker.spotify.auth

import android.content.Context

class AndroidSpotifyClientSettingsStorage(private val context: Context) : SpotifyClientSettingsStorage {
    private val preferences = context.applicationContext.getSharedPreferences("spotify-client-settings", Context.MODE_PRIVATE)
    override suspend fun readClientId(): String? = preferences.getString("client_id", null)
    override suspend fun writeClientId(clientId: String) {
        check(preferences.edit().putString("client_id", clientId).commit()) { "Could not save Spotify Client ID." }
    }
    override suspend fun savePendingAuthorization(state: String, verifier: String) {
        check(preferences.edit().putString("pending_state", state).putString("pending_verifier", verifier).commit())
    }
    override suspend fun readPendingAuthorization(): PendingSpotifyAuthorization? {
        val state = preferences.getString("pending_state", null) ?: return null
        val verifier = preferences.getString("pending_verifier", null) ?: return null
        return PendingSpotifyAuthorization(state, verifier)
    }
    override suspend fun clearPendingAuthorization() {
        check(preferences.edit().remove("pending_state").remove("pending_verifier").commit())
    }
    override suspend fun saveTokens(tokens: SpotifyTokens) = AndroidSpotifyTokenVault.save(context, tokens)
    override suspend fun readTokens(): SpotifyTokens? = AndroidSpotifyTokenVault.read(context)
    override suspend fun clearTokens() = AndroidSpotifyTokenVault.clear(context)
}
