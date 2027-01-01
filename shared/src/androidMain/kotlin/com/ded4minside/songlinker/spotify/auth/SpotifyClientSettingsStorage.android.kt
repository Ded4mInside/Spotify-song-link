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
}
