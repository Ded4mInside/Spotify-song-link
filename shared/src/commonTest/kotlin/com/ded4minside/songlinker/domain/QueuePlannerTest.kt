package com.ded4minside.songlinker.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class QueuePlannerTest {
    private fun track(id: String) = SpotifyTrack(
        id = id,
        uri = "spotify:track:$id",
        name = "Track $id",
        artists = listOf("Artist")
    )

    private fun link(
        id: String,
        primary: String = "current",
        followUp: String,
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
    fun addsOnlyFollowUpsMissingFromTheFirstThreeQueuePositions() {
        val links = listOf(
            link("one", followUp = "already-queued", createdAt = 1L),
            link("two", followUp = "missing-a", createdAt = 2L),
            link("three", followUp = "missing-b", createdAt = 3L),
            link("disabled", followUp = "disabled", enabled = false)
        )
        val snapshot = PlaybackQueueSnapshot(
            currentTrackId = "current",
            upcomingTrackIds = listOf("already-queued", "other", "another", "outside-lookahead")
        )

        assertEquals(
            listOf("missing-a", "missing-b"),
            QueuePlanner().plan(snapshot, links).map { it.id }
        )
    }

    @Test
    fun returnsNothingWhenNoTrackIsPlaying() {
        assertEquals(
            emptyList(),
            QueuePlanner().plan(PlaybackQueueSnapshot(null, emptyList()), listOf(link("one", followUp = "next")))
        )
    }

    @Test
    fun ignoresLinksForOtherPrimaryTracks() {
        assertEquals(
            emptyList(),
            QueuePlanner().plan(
                PlaybackQueueSnapshot("current", emptyList()),
                listOf(link("other", primary = "different", followUp = "next"))
            )
        )
    }

    @Test
    fun doesNotReturnTheSameFollowUpTwice() {
        val links = listOf(
            link("first", followUp = "next", createdAt = 1L),
            link("second", followUp = "next", createdAt = 2L)
        )
        assertEquals(
            listOf("next"),
            QueuePlanner().plan(PlaybackQueueSnapshot("current", emptyList()), links).map { it.id }
        )
    }

    @Test
    fun queueLookAheadCanBeConfigured() {
        val planner = QueuePlanner(queueLookAhead = 1)
        val snapshot = PlaybackQueueSnapshot("current", listOf("first", "second"))
        assertEquals(
            listOf("next"),
            planner.plan(snapshot, listOf(link("one", followUp = "next"))).map { it.id }
        )
    }
}
