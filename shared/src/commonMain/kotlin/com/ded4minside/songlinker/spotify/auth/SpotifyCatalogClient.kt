package com.ded4minside.songlinker.spotify.auth

import com.ded4minside.songlinker.domain.SpotifyTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SpotifyCatalogClient {
    suspend fun searchTracks(accessToken: String, query: String, limit: Int = 20): List<SpotifyTrack> {
        require(accessToken.isNotBlank()) { "Connect Spotify before searching the catalog." }
        require(query.isNotBlank()) { "Enter a song or artist to search." }
        require(limit in 1..50)
        return withContext(Dispatchers.IO) {
            requestSpotifyTrackSearch(accessToken, query.trim(), limit)
        }
    }
}

internal expect suspend fun requestSpotifyTrackSearch(
    accessToken: String,
    query: String,
    limit: Int
): List<SpotifyTrack>
