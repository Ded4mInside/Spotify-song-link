package com.ded4minside.songlinker.spotify.auth

import com.ded4minside.songlinker.domain.SpotifyTrack
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal actual suspend fun requestSpotifyTrackSearch(
    accessToken: String,
    query: String,
    limit: Int
): List<SpotifyTrack> {
    val encodedQuery = URLEncoder.encode(query, "UTF-8")
    val url = URL("https://api.spotify.com/v1/search?q=$encodedQuery&type=track&limit=$limit")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15_000
        readTimeout = 15_000
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val status = connection.responseCode
        val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val message = when (status) {
                401 -> "Spotify session expired. Reconnect your account and try again."
                403 -> "Spotify has not granted this app access to catalog search."
                429 -> "Spotify rate limit reached. Wait a moment and try again."
                else -> "Spotify catalog search failed (HTTP $status)."
            }
            error(message)
        }
        val tracks = jsonProperty(response, "tracks") ?: return emptyList()
        val items = jsonProperty(tracks, "items") ?: return emptyList()
        return jsonArrayItems(items).mapNotNull { item ->
            val id = jsonStringProperty(item, "id") ?: return@mapNotNull null
            val uri = jsonStringProperty(item, "uri") ?: return@mapNotNull null
            val name = jsonStringProperty(item, "name") ?: return@mapNotNull null
            val artistsJson = jsonProperty(item, "artists") ?: "[]"
            val artists = jsonArrayItems(artistsJson).mapNotNull { jsonStringProperty(it, "name") }
            if (artists.isEmpty()) return@mapNotNull null
            val album = jsonProperty(item, "album")
            val images = album?.let { jsonProperty(it, "images") }
            val art = images?.let { jsonArrayItems(it).firstOrNull() }?.let { jsonStringProperty(it, "url") }
            SpotifyTrack(id, uri, name, artists, art)
        }
    } finally {
        connection.disconnect()
    }
}

private fun jsonProperty(json: String, key: String): String? {
    var index = json.indexOf('{')
    if (index < 0) return null
    index++
    while (index < json.length) {
        while (index < json.length && (json[index].isWhitespace() || json[index] == ',')) index++
        if (index >= json.length || json[index] == '}') return null
        if (json[index] != '"') return null
        val keyEnd = stringEnd(json, index) ?: return null
        val property = decodeJsonString(json.substring(index, keyEnd + 1))
        index = keyEnd + 1
        while (index < json.length && json[index].isWhitespace()) index++
        if (index >= json.length || json[index] != ':') return null
        index++
        while (index < json.length && json[index].isWhitespace()) index++
        val valueStart = index
        val valueEnd = valueEnd(json, valueStart) ?: return null
        if (property == key) return json.substring(valueStart, valueEnd)
        index = valueEnd
    }
    return null
}

private fun jsonStringProperty(json: String, key: String): String? {
    val value = jsonProperty(json, key) ?: return null
    if (value.length < 2 || value.first() != '"' || value.last() != '"') return null
    return decodeJsonString(value)
}

private fun jsonArrayItems(array: String): List<String> {
    if (array.isEmpty() || array.first() != '[') return emptyList()
    val result = mutableListOf<String>()
    var index = 1
    while (index < array.length) {
        while (index < array.length && (array[index].isWhitespace() || array[index] == ',')) index++
        if (index >= array.length || array[index] == ']') break
        val end = valueEnd(array, index) ?: break
        result += array.substring(index, end)
        index = end
    }
    return result
}

private fun valueEnd(json: String, start: Int): Int? {
    if (start >= json.length) return null
    if (json[start] == '"') return stringEnd(json, start)?.plus(1)
    if (json[start] == '{' || json[start] == '[') {
        val stack = mutableListOf<Char>()
        var index = start
        var inString = false
        var escaped = false
        while (index < json.length) {
            val char = json[index]
            if (inString) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') inString = false
            } else {
                when (char) {
                    '"' -> inString = true
                    '{', '[' -> stack.add(char)
                    '}' -> {
                        if (stack.isEmpty() || stack.removeAt(stack.lastIndex) != '{') return null
                        if (stack.isEmpty()) return index + 1
                    }
                    ']' -> {
                        if (stack.isEmpty() || stack.removeAt(stack.lastIndex) != '[') return null
                        if (stack.isEmpty()) return index + 1
                    }
                }
            }
            index++
        }
        return null
    }
    var index = start
    while (index < json.length && json[index] != ',' && json[index] != '}' && json[index] != ']' ) index++
    return index
}

private fun stringEnd(json: String, start: Int): Int? {
    if (start >= json.length || json[start] != '"') return null
    var index = start + 1
    var escaped = false
    while (index < json.length) {
        val char = json[index]
        if (escaped) escaped = false
        else if (char == '\\') escaped = true
        else if (char == '"') return index
        index++
    }
    return null
}

private fun decodeJsonString(quoted: String): String {
    val output = StringBuilder()
    var index = 1
    while (index < quoted.length - 1) {
        val char = quoted[index++]
        if (char != '\\') {
            output.append(char)
            continue
        }
        if (index >= quoted.length - 1) break
        when (val escaped = quoted[index++]) {
            '"', '\\', '/' -> output.append(escaped)
            'b' -> output.append('\b')
            'f' -> output.append('\u000c')
            'n' -> output.append('\n')
            'r' -> output.append('\r')
            't' -> output.append('\t')
            'u' -> {
                if (index + 4 <= quoted.length - 1) {
                    val code = quoted.substring(index, index + 4).toIntOrNull(16)
                    if (code != null) output.append(code.toChar())
                    index += 4
                }
            }
            else -> output.append(escaped)
        }
    }
    return output.toString()
}
