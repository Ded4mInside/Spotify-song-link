package com.ded4minside.songlinker.data

import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SongLinkValidator
import com.ded4minside.songlinker.domain.SpotifyTrack

/**
 * Versioned, delimiter-safe text encoding for local persistence and backups.
 *
 * Each value is length-prefixed, so titles and artist names may contain any
 * punctuation or line breaks without corrupting adjacent records.
 */
object SongLinkCodec {
    private const val HEADER = "SONG-LINKER-1"

    fun encode(links: List<SongLink>): String = buildString {
        append(HEADER)
        appendField(links.size.toString())
        links.forEach { link ->
            require(SongLinkValidator.validate(link).isValid) {
                "Cannot encode an invalid song link: ${link.id}"
            }
            appendField(link.id)
            appendField(if (link.enabled) "1" else "0")
            appendField(link.createdAtEpochMillis.toString())
            appendField(link.updatedAtEpochMillis.toString())
            appendTrack(link.primaryTrack)
            appendTrack(link.followUpTrack)
        }
    }

    fun decode(encoded: String): List<SongLink> {
        require(encoded.startsWith(HEADER)) { "Unsupported Song Linker data format" }
        val reader = FieldReader(encoded, HEADER.length)
        val count = reader.readRequired().toIntOrNull()
            ?: throw IllegalArgumentException("Invalid song link count")
        require(count in 0..100_000) { "Song link count is outside the supported range" }

        val links = List(count) {
            val id = reader.readRequired()
            val enabled = when (reader.readRequired()) {
                "1" -> true
                "0" -> false
                else -> throw IllegalArgumentException("Invalid enabled flag")
            }
            val createdAt = reader.readRequired().toLongOrNull()
                ?: throw IllegalArgumentException("Invalid creation timestamp")
            val updatedAt = reader.readRequired().toLongOrNull()
                ?: throw IllegalArgumentException("Invalid update timestamp")
            val primary = reader.readTrack()
            val followUp = reader.readTrack()
            SongLink(
                id = id,
                primaryTrack = primary,
                followUpTrack = followUp,
                enabled = enabled,
                createdAtEpochMillis = createdAt,
                updatedAtEpochMillis = updatedAt
            ).also { link ->
                require(SongLinkValidator.validate(link).isValid) {
                    "Stored song link failed validation"
                }
            }
        }
        reader.requireFinished()
        return links
    }

    private fun StringBuilder.appendTrack(track: SpotifyTrack) {
        appendField(track.id)
        appendField(track.uri)
        appendField(track.name)
        appendField(track.artists.size.toString())
        for (artist in track.artists) this.appendField(artist)
        appendField(track.albumArtUrl)
    }

    private fun StringBuilder.appendField(value: String?) {
        if (value == null) {
            append("-1:")
        } else {
            append(value.length)
            append(':')
            append(value)
        }
    }

    private class FieldReader(
        private val source: String,
        private var offset: Int
    ) {
        fun readRequired(): String =
            readField() ?: throw IllegalArgumentException("Unexpected null field")

        fun readTrack(): SpotifyTrack {
            val id = readRequired()
            val uri = readRequired()
            val name = readRequired()
            val artistCount = readRequired().toIntOrNull()
                ?: throw IllegalArgumentException("Invalid artist count")
            require(artistCount in 1..100) { "Artist count is outside the supported range" }
            val artists = List(artistCount) { readRequired() }
            return SpotifyTrack(
                id = id,
                uri = uri,
                name = name,
                artists = artists,
                albumArtUrl = readField()
            )
        }

        fun requireFinished() {
            require(offset == source.length) { "Unexpected trailing data" }
        }

        private fun readField(): String? {
            require(offset <= source.length) { "Unexpected end of data" }
            val separator = source.indexOf(':', offset)
            require(separator >= offset) { "Malformed field length" }
            val length = source.substring(offset, separator).toIntOrNull()
                ?: throw IllegalArgumentException("Malformed field length")
            offset = separator + 1
            if (length == -1) return null
            require(length >= 0 && length <= source.length - offset) {
                "Field length is outside the available data"
            }
            return source.substring(offset, offset + length).also { offset += length }
        }
    }
}
