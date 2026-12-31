package com.ded4minside.songlinker.domain

/**
 * A read-only view of Spotify's currently playing track and upcoming queue.
 * The queue list should contain the first items in playback order.
 */
data class PlaybackQueueSnapshot(
    val currentTrackId: String?,
    val upcomingTrackIds: List<String>
)

/**
 * Produces queue additions for one playback poll.
 *
 * Only enabled links matching the current track are considered. Existing
 * entries in the first [queueLookAhead] upcoming positions are left alone.
 * This planner performs no network calls and never mutates the snapshot.
 */
class QueuePlanner(
    private val queueLookAhead: Int = 3
) {
    init {
        require(queueLookAhead > 0) { "Queue look-ahead must be positive" }
    }

    fun plan(
        snapshot: PlaybackQueueSnapshot,
        links: Iterable<SongLink>
    ): List<SpotifyTrack> {
        val currentTrackId = snapshot.currentTrackId ?: return emptyList()
        if (currentTrackId.isBlank()) return emptyList()

        val upcoming = snapshot.upcomingTrackIds
            .take(queueLookAhead)
            .toSet()

        return matchingEnabledLinks(links, currentTrackId)
            .map { it.followUpTrack }
            .filterNot { it.id in upcoming }
            .distinctBy { it.id }
    }
}
