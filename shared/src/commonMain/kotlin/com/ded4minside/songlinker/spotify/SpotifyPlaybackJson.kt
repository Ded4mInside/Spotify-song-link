package com.ded4minside.songlinker.spotify

/**
 * Small, scope-aware JSON reader for the Spotify playback payloads.
 *
 * Spotify track objects contain nested album and artist objects which also
 * have an "id" field. Only direct properties of the supplied JSON object are
 * considered, so a track ID can never accidentally resolve to an album ID.
 */
internal object SpotifyPlaybackJson {
    fun objectValue(json: String, key: String): String? =
        value(json, key)?.takeIf { it.trimStart().startsWith("{") }

    fun string(json: String, key: String): String? {
        val raw = value(json, key)?.trim() ?: return null
        if (raw.length < 2 || raw.first() != '"' || raw.last() != '"') return null
        return decodeString(raw)
    }

    fun long(json: String, key: String): Long? = value(json, key)?.trim()?.toLongOrNull()

    fun boolean(json: String, key: String): Boolean? =
        when (value(json, key)?.trim()) {
            "true" -> true
            "false" -> false
            else -> null
        }

    fun array(json: String, key: String): List<String> {
        val raw = value(json, key)?.trim() ?: return emptyList()
        if (raw.firstOrNull() != '[') return emptyList()
        val result = mutableListOf<String>()
        var index = 1
        while (index < raw.length) {
            while (index < raw.length && (raw[index].isWhitespace() || raw[index] == ',')) index++
            if (index >= raw.length || raw[index] == ']') break
            val end = endValue(raw, index) ?: return emptyList()
            result += raw.substring(index, end)
            index = end
        }
        return result
    }

    private fun value(json: String, wantedKey: String): String? {
        val source = json.trim()
        if (source.firstOrNull() != '{') return null
        var index = 1
        while (index < source.length) {
            while (index < source.length && (source[index].isWhitespace() || source[index] == ',')) index++
            if (index >= source.length || source[index] == '}') return null
            if (source[index] != '"') return null
            val keyEnd = endString(source, index) ?: return null
            val key = decodeString(source.substring(index, keyEnd + 1))
            index = keyEnd + 1
            while (index < source.length && source[index].isWhitespace()) index++
            if (index >= source.length || source[index] != ':') return null
            index++
            while (index < source.length && source[index].isWhitespace()) index++
            val end = endValue(source, index) ?: return null
            if (key == wantedKey) return source.substring(index, end)
            index = end
        }
        return null
    }

    private fun endValue(source: String, start: Int): Int? {
        if (start >= source.length) return null
        if (source[start] == '"') return endString(source, start)?.plus(1)
        if (source[start] != '{' && source[start] != '[') {
            var index = start
            while (index < source.length && source[index] != ',' && source[index] != '}' && source[index] != ']') index++
            return index.takeIf { it > start }
        }
        val stack = mutableListOf<Char>()
        var quoted = false
        var escaped = false
        for (index in start until source.length) {
            val character = source[index]
            if (quoted) {
                if (escaped) escaped = false
                else if (character == '\\\\') escaped = true
                else if (character == '"') quoted = false
            } else {
                when (character) {
                    '"' -> quoted = true
                    '{', '[' -> stack.add(character)
                    '}', ']' -> {
                        if (stack.isEmpty()) return null
                        val opening = stack.removeAt(stack.lastIndex)
                        if ((opening == '{' && character != '}') || (opening == '[' && character != ']')) return null
                        if (stack.isEmpty()) return index + 1
                    }
                }
            }
        }
        return null
    }

    private fun endString(source: String, start: Int): Int? {
        if (start >= source.length || source[start] != '"') return null
        var escaped = false
        for (index in start + 1 until source.length) {
            val character = source[index]
            if (escaped) escaped = false
            else if (character == '\\\\') escaped = true
            else if (character == '"') return index
        }
        return null
    }

    private fun decodeString(raw: String): String {
        val result = StringBuilder()
        var index = 1
        while (index < raw.length - 1) {
            val character = raw[index++]
            if (character != '\\\\') {
                result.append(character)
                continue
            }
            if (index >= raw.length - 1) return result.toString()
            when (val escaped = raw[index++]) {
                '"' -> result.append('"')
                '\\\\' -> result.append('\\\\')
                '/' -> result.append('/')
                'b' -> result.append('\\b')
                'f' -> result.append('\\u000c')
                'n' -> result.append('\\n')
                'r' -> result.append('\\r')
                't' -> result.append('\\t')
                'u' -> {
                    if (index + 4 > raw.length - 1) return result.toString()
                    val codeUnit = raw.substring(index, index + 4).toIntOrNull(16) ?: return result.toString()
                    result.append(codeUnit.toChar())
                    index += 4
                }
                else -> return result.toString()
            }
        }
        return result.toString()
    }
}
