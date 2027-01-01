package com.ded4minside.songlinker.spotify.auth

/** Stores only the public Spotify application Client ID, never a Client Secret. */
interface SpotifyClientSettingsStorage {
    suspend fun readClientId(): String?
    suspend fun writeClientId(clientId: String)
}
