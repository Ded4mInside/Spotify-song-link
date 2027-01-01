package com.ded4minside.songlinker.spotify.auth

import android.content.Context

class AndroidSpotifyClientSettingsStorage(context: Context) : SpotifyClientSettingsStorage {
    private val preferences = context.applicationContext.getSharedPreferences("spotify-client-settings", Context.MODE_PRIVATE)
    override suspend fun readClientId(): String? = preferences.getString("client_id", null)
    override suspend fun writeClientId(clientId: String) {
        check(preferences.edit().putString("client_id", clientId).commit()) { "Could not save Spotify Client ID." }
    }
}
