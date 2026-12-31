package com.ded4minside.songlinker.data

import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SpotifyTrack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SongLinkCodecTest {
    private fun sampleLink(id: String = "link-1") = SongLink(
        id = id,
        primaryTrack = SpotifyTrack(
            id = "primary-id",
            uri = "spotify:track:primary-id",
            name = "Parabol: (Live)\n",
            artists = listOf("Tool", "A second artist"),
            albumArtUrl = "https://example.com/art?size=large&v=2"
        ),
        followUpTrack = SpotifyTrack(
            id = "follow-up-id",
            uri = "spotify:track:follow-up-id",
            name = "Parabola",
            artists = listOf("Tool")
        ),
        enabled = false,
        createdAtEpochMillis = 1234L,
        updatedAtEpochMillis = 5678L
    )

    @Test
    fun roundTripsMultipleLinksAndSpecialCharacters() {
        val original = listOf(sampleLink(), sampleLink("link-2"))
        assertEquals(original, SongLinkCodec.decode(SongLinkCodec.encode(original)))
    }

    @Test
    fun roundTripsAnEmptyCollection() {
        assertEquals(emptyList(), SongLinkCodec.decode(SongLinkCodec.encode(emptyList())))
    }

    @Test
    fun rejectsUnsupportedFormatVersion() {
        assertFailsWith<IllegalArgumentException> {
            SongLinkCodec.decode("SONG-LINKER-99")
        }
    }

    @Test
    fun rejectsTruncatedData() {
        val encoded = SongLinkCodec.encode(listOf(sampleLink()))
        assertFailsWith<IllegalArgumentException> {
            SongLinkCodec.decode(encoded.dropLast(3))
        }
    }
}
