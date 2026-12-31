package com.ded4minside.songlinker.domain

/**
 * A track selected from Spotify's catalog. The URI and ID must come from the
 * actual Spotify search result; callers must never manufacture either value.
 */
data class SpotifyTrack(
    val id: String,
    val uri: String,
    val name: String,
    val artists: List<String>,
    val albumArtUrl: String? = null
)

/**
 * One independent primary -> follow-up pair. This model intentionally has no
 * parent, child, branch, or multi-track sequence fields.
 */
data class SongLink(
    val id: String,
    val primaryTrack: SpotifyTrack,
    val followUpTrack: SpotifyTrack,
    val enabled: Boolean = true,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis
)

enum class SongLinkValidationError {
    EMPTY_LINK_ID,
    EMPTY_TRACK_ID,
    INVALID_TRACK_URI,
    EMPTY_TRACK_NAME,
    EMPTY_ARTISTS,
    SAME_TRACK_PAIR,
    INVALID_TIMESTAMP
}

data class SongLinkValidationResult(
    val errors: Set<SongLinkValidationError>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

object SongLinkValidator {
    fun validate(link: SongLink): SongLinkValidationResult {
        val errors = mutableSetOf<SongLinkValidationError>()

        if (link.id.isBlank()) errors += SongLinkValidationError.EMPTY_LINK_ID
        validateTrack(link.primaryTrack, errors)
        validateTrack(link.followUpTrack, errors)

        if (link.primaryTrack.id.isNotBlank() &&
            link.primaryTrack.id == link.followUpTrack.id
        ) {
            errors += SongLinkValidationError.SAME_TRACK_PAIR
        }

        if (link.createdAtEpochMillis < 0L ||
            link.updatedAtEpochMillis < link.createdAtEpochMillis
        ) {
            errors += SongLinkValidationError.INVALID_TIMESTAMP
        }

        return SongLinkValidationResult(errors)
    }

    private fun validateTrack(
        track: SpotifyTrack,
        errors: MutableSet<SongLinkValidationError>
    ) {
        if (track.id.isBlank()) errors += SongLinkValidationError.EMPTY_TRACK_ID
        val uriId = track.uri
            .takeIf { it.startsWith("spotify:track:") }
            ?.removePrefix("spotify:track:")
        if (uriId.isNullOrBlank() || uriId != track.id) {
            errors += SongLinkValidationError.INVALID_TRACK_URI
        }
        if (track.name.isBlank()) errors += SongLinkValidationError.EMPTY_TRACK_NAME
        if (track.artists.isEmpty() || track.artists.any { it.isBlank() }) {
            errors += SongLinkValidationError.EMPTY_ARTISTS
        }
    }
}

/**
 * Stable conflict policy: when several enabled links share a primary track,
 * return every distinct follow-up in creation order, then ID order. This
 * avoids silently dropping a user's separate links while keeping execution
 * deterministic across platforms.
 */
fun matchingEnabledLinks(
    links: Iterable<SongLink>,
    currentTrackId: String
): List<SongLink> =
    links.asSequence()
        .filter { it.enabled && it.primaryTrack.id == currentTrackId }
        .sortedWith(compareBy<SongLink> { it.createdAtEpochMillis }.thenBy { it.id })
        .distinctBy { it.followUpTrack.id }
        .toList()
