package com.ded4minside.songlinker.spotify.auth

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal actual suspend fun requestSpotifyToken(parameters: Map<String, String>, nowEpochMillis: Long): SpotifyTokens {
    val body = parameters.entries.joinToString("&") { "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}" }
    val connection = (URL(SpotifyOAuth.TOKEN_ENDPOINT).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15_000
        readTimeout = 15_000
        doOutput = true
        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
    }
    try {
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299) error("Spotify token request failed (HTTP $status).")
        val access = jsonString(response, "access_token") ?: error("Spotify response omitted access token.")
        val refresh = jsonString(response, "refresh_token") ?: parameters["refresh_token"] ?: error("Spotify response omitted refresh token.")
        val expires = jsonNumber(response, "expires_in") ?: error("Spotify response omitted token expiry.")
        return SpotifyTokens(access, refresh, nowEpochMillis + expires * 1000L,
            jsonString(response, "token_type") ?: "Bearer", jsonString(response, "scope").orEmpty())
    } finally {
        connection.disconnect()
    }
}

private fun jsonString(json: String, key: String): String? =
    Regex("\\\""+Regex.escape(key)+"\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"").find(json)?.groupValues?.get(1)
private fun jsonNumber(json: String, key: String): Long? =
    Regex("\\\""+Regex.escape(key)+"\\\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLongOrNull()
