package com.ded4minside.songlinker.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongLinkValidatorTest {
    private fun track(id: String, title: String = "Track $id") = SpotifyTrack(
        id = id,
        uri = "spotify:track:$id",
        name = title,
        artists = listOf("Artist")
    )

    private fun link(
        id: String,
        primary: String = "primary",
        followUp: String = "follow-up",
        enabled: Boolean = true,
        createdAt: Long = 1L
    ) = SongLink(
        id = id,
        primaryTrack = track(primary),
        followUpTrack = track(followUp),
        enabled = enabled,
        createdAtEpochMillis = createdAt
    )

    @Test
    fun acceptsAnIndependentTwoTrackLink() {
        assertTrue(SongLinkValidator.validate(link("one")).isValid)
    }

    @Test
    fun rejectsATrackLinkedToItself() {
        val result = SongLinkValidator.validate(link("self", primary = "same", followUp = "same"))
        assertFalse(result.isValid)
        assertTrue(SongLinkValidationError.SAME_TRACK_PAIR in result.errors)
    }

    @Test
    fun rejectsMalformedSpotifyTrackUri() {
        val original = link("bad-uri")
        val invalid = original.copy(
            primaryTrack = original.primaryTrack.copy(uri = "https://example.com/track")
        )
        assertTrue(
            SongLinkValidationError.INVALID_TRACK_URI in
                SongLinkValidator.validate(invalid).errors
        )
    }

    @Test
    fun rejectsUriWhoseTrackIdDoesNotMatchTheSelectedTrack() {
        val original = link("mismatched")
        val invalid = original.copy(
            primaryTrack = original.primaryTrack.copy(uri = "spotify:track:different-id")
        )
        assertTrue(
            SongLinkValidationError.INVALID_TRACK_URI in
                SongLinkValidator.validate(invalid).errors
        )
    }

    @Test
    fun matchingLinksAreEnabledDistinctAndDeterministicallyOrdered() {
        val links = listOf(
            link("later", followUp = "b", createdAt = 20L),
            link("disabled", followUp = "c", enabled = false, createdAt = 1L),
            link("earlier", followUp = "a", createdAt = 10L),
            link("duplicate-follow-up", followUp = "a", createdAt = 5L),
            link("other-primary", primary = "elsewhere")
        )

        assertEquals(
            listOf("duplicate-follow-up", "later"),
            matchingEnabledLinks(links, "primary").map { it.id }
        )
    }
}
