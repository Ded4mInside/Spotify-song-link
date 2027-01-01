package com.ded4minside.songlinker.spotify

import com.ded4minside.songlinker.domain.PlaybackQueueSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SpotifyPlaybackSnapshot(
    val queue: PlaybackQueueSnapshot,
    val isPlaying: Boolean,
    val playbackTimestamp: Long?
)

class SpotifyApiException(
    val statusCode: Int,
    val retryAfterSeconds: Long? = null,
    message: String
) : Exception(message)

interface SpotifyPlaybackGateway {
    suspend fun getSnapshot(accessToken: String): SpotifyPlaybackSnapshot?
    suspend fun addToQueue(accessToken: String, trackUri: String)
}

object SpotifyPlaybackClient : SpotifyPlaybackGateway {
    override suspend fun getSnapshot(accessToken: String): SpotifyPlaybackSnapshot? {
        require(accessToken.isNotBlank())
        return withContext(Dispatchers.IO) { requestSpotifyPlaybackSnapshot(accessToken) }
    }

    override suspend fun addToQueue(accessToken: String, trackUri: String) {
        require(accessToken.isNotBlank())
        require(trackUri.startsWith("spotify:track:"))
        withContext(Dispatchers.IO) { requestSpotifyAddToQueue(accessToken, trackUri) }
    }
}

internal expect suspend fun requestSpotifyPlaybackSnapshot(accessToken: String): SpotifyPlaybackSnapshot?
internal expect suspend fun requestSpotifyAddToQueue(accessToken: String, trackUri: String)
