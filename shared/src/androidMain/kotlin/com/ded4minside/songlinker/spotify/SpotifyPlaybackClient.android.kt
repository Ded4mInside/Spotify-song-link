package com.ded4minside.songlinker.spotify

import com.ded4minside.songlinker.domain.PlaybackQueueSnapshot
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal actual suspend fun requestSpotifyPlaybackSnapshot(accessToken: String): SpotifyPlaybackSnapshot? {
    val currentResponse = request("GET", "https://api.spotify.com/v1/me/player/currently-playing", accessToken)
    if (currentResponse.status == 204) return null
    val current = currentResponse.body
    val item = jsonObject(current, "item")
    val currentId = item?.let { jsonString(it, "id") }
    val playing = jsonBoolean(current, "is_playing") ?: false
    val timestamp = jsonLong(current, "timestamp")
    val queueResponse = request("GET", "https://api.spotify.com/v1/me/player/queue", accessToken)
    val queueJson = if (queueResponse.status == 204) "" else queueResponse.body
    val queueItems = jsonArray(queueJson, "queue").mapNotNull { jsonString(it, "id") }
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

private fun jsonObject(json: String, key: String): String? = jsonValue(json, key)?.takeIf { it.startsWith("{") }
private fun jsonString(json: String, key: String): String? {
    val value = jsonValue(json, key) ?: return null
    if (value.length < 2 || value.first() != '"' || value.last() != '"') return null
    return decode(value)
}
private fun jsonLong(json: String, key: String): Long? = jsonValue(json, key)?.toLongOrNull()
private fun jsonBoolean(json: String, key: String): Boolean? = jsonValue(json, key)?.toBooleanStrictOrNull()
private fun jsonArray(json: String, key: String): List<String> {
    val raw = jsonValue(json, key) ?: return emptyList()
    if (!raw.startsWith("[")) return emptyList()
    val items = mutableListOf<String>()
    var i = 1
    while (i < raw.length) {
        while (i < raw.length && (raw[i].isWhitespace() || raw[i] == ',')) i++
        if (i >= raw.length || raw[i] == ']') break
        val end = endValue(raw, i) ?: break
        items += raw.substring(i, end)
        i = end
    }
    return items
}
private fun jsonValue(json: String, key: String): String? {
    var i = 0
    while (i < json.length) {
        val keyStart = json.indexOf('"', i)
        if (keyStart < 0) return null
        val keyEnd = endString(json, keyStart) ?: return null
        val found = decode(json.substring(keyStart, keyEnd + 1))
        i = keyEnd + 1
        while (i < json.length && json[i].isWhitespace()) i++
        if (i >= json.length || json[i] != ':') continue
        i++
        while (i < json.length && json[i].isWhitespace()) i++
        val end = endValue(json, i) ?: return null
        if (found == key) return json.substring(i, end)
        i = end
    }
    return null
}
private fun endValue(s: String, start: Int): Int? {
    if (start >= s.length) return null
    if (s[start] == '"') return endString(s, start)?.plus(1)
    if (s[start] != '{' && s[start] != '[') {
        var i = start
        while (i < s.length && s[i] != ',' && s[i] != '}' && s[i] != ']') i++
        return i
    }
    val stack = mutableListOf<Char>()
    var quoted = false
    var escaped = false
    for (i in start until s.length) {
        val ch = s[i]
        if (quoted) {
            if (escaped) escaped = false else if (ch == '\\') escaped = true else if (ch == '"') quoted = false
        } else when (ch) {
            '"' -> quoted = true
            '{', '[' -> stack.add(ch)
            '}', ']' -> {
                if (stack.isEmpty()) return null
                stack.removeAt(stack.lastIndex)
                if (stack.isEmpty()) return i + 1
            }
        }
    }
    return null
}
private fun endString(s: String, start: Int): Int? {
    var escaped = false
    for (i in start + 1 until s.length) {
        if (escaped) escaped = false else if (s[i] == '\\') escaped = true else if (s[i] == '"') return i
    }
    return null
}
private fun decode(raw: String): String {
    val out = StringBuilder()
    var i = 1
    while (i < raw.length - 1) {
        val c = raw[i++]
        if (c != '\\') out.append(c) else if (i < raw.length - 1) {
            when (val e = raw[i++]) {
                '"', '\\', '/' -> out.append(e)
                'b' -> out.append('\b')
                'f' -> out.append('\u000c')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> { if (i + 4 <= raw.length - 1) { raw.substring(i, i + 4).toIntOrNull(16)?.let { out.append(it.toChar()) }; i += 4 } }
                else -> out.append(e)
            }
        }
    }
    return out.toString()
}
