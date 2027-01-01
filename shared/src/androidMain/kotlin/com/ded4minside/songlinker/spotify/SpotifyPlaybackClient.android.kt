package com.ded4minside.songlinker.spotify

import com.ded4minside.songlinker.domain.PlaybackQueueSnapshot
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal actual suspend fun requestSpotifyPlaybackSnapshot(accessToken: String): SpotifyPlaybackSnapshot? {
    val currentResponse = request("GET", "https://api.spotify.com/v1/me/player/currently-playing", accessToken)
    if (currentResponse.status == 204) return null
    val current = currentResponse.body
    val item = SpotifyPlaybackJson.objectValue(current, "item")
    val currentId = item?.let { SpotifyPlaybackJson.string(it, "id") }
    val playing = SpotifyPlaybackJson.boolean(current, "is_playing") ?: false
    val timestamp = SpotifyPlaybackJson.long(current, "timestamp")
    val queueResponse = request("GET", "https://api.spotify.com/v1/me/player/queue", accessToken)
    val queueJson = if (queueResponse.status == 204) "" else queueResponse.body
    val queueItems = SpotifyPlaybackJson.array(queueJson, "queue").mapNotNull { SpotifyPlaybackJson.string(it, "id") }
    return SpotifyPlaybackSnapshot(
        PlaybackQueueSnapshot(currentId, queueItems),
        playing,
        timestamp
    )
}

internal actual suspend fun requestSpotifyAddToQueue(accessToken: String, trackUri: String) {
    val encoded = URLEncoder.encode(trackUri, "UTF-8")
    request("POST", "https://api.spotify.com/v1/me/player/queue?uri=$encoded", accessToken)
}

private data class ApiResponse(val status: Int, val body: String)

private fun request(method: String, endpoint: String, token: String): ApiResponse {
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 15_000
        readTimeout = 15_000
        setRequestProperty("Authorization", "Bearer $token")
        setRequestProperty("Accept", "application/json")
        if (method == "POST") doOutput = true
    }
    try {
        val status = connection.responseCode
        val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299 && status != 204) {
            val retry = connection.getHeaderField("Retry-After")?.toLongOrNull()
            val message = when (status) {
                401 -> "Spotify session expired. Reconnect your account."
                403 -> "Spotify denied playback access. Check Premium eligibility and Developer app access."
                404 -> "No active Spotify playback device was found."
                429 -> "Spotify rate limit reached. Retry after ${retry ?: 5} seconds."
                else -> "Spotify playback request failed (HTTP $status)."
            }
            throw SpotifyApiException(status, retry, message)
        }
        return ApiResponse(status, body)
    } finally { connection.disconnect() }
}

