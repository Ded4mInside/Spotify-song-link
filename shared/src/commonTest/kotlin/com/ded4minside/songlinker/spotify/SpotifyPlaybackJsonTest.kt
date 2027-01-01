package com.ded4minside.songlinker.spotify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpotifyPlaybackJsonTest {
    @Test
    fun readsTrackIdInsteadOfNestedAlbumOrArtistIds() {
        val current = """
            {
              "item": {
                "album": { "id": "album-id" },
                "artists": [{ "id": "artist-id" }],
                "id": "track-id",
                "name": "Example"
              },
              "is_playing": true,
              "timestamp": 12345
            }
        """.trimIndent()

        val item = SpotifyPlaybackJson.objectValue(current, "item")
        assertEquals("track-id", SpotifyPlaybackJson.string(item!!, "id"))
        assertEquals(true, SpotifyPlaybackJson.boolean(current, "is_playing"))
        assertEquals(12345L, SpotifyPlaybackJson.long(current, "timestamp"))
    }

    @Test
    fun readsEachQueueTrackIdFromItsOwnObjectScope() {
        val response = """
            {
              "queue": [
                { "album": { "id": "album-a" }, "artists": [{ "id": "artist-a" }], "id": "track-a" },
                { "album": { "id": "album-b" }, "id": "track-b" }
              ]
            }
        """.trimIndent()

        val ids = SpotifyPlaybackJson.array(response, "queue")
            .mapNotNull { SpotifyPlaybackJson.string(it, "id") }
        assertEquals(listOf("track-a", "track-b"), ids)
    }

    @Test
    fun ignoresNestedPropertiesWhenLookingUpAnObjectField() {
        val json = """{"nested":{"id":"nested-id"},"name":"root-name"}"""
        assertNull(SpotifyPlaybackJson.string(json, "id"))
        assertEquals("root-name", SpotifyPlaybackJson.string(json, "name"))
    }

    @Test
    fun decodesEscapedTrackNames() {
        val json = """{"name":"A \"quoted\" song \\u266B"}"""
        assertEquals("A \"quoted\" song ♫", SpotifyPlaybackJson.string(json, "name"))
    }
}
