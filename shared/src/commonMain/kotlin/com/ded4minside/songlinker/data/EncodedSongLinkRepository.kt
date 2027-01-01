package com.ded4minside.songlinker.data

import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SongLinkRepository
import com.ded4minside.songlinker.domain.SongLinkValidator

/**
 * Local repository backed by the platform's private application storage.
 *
 * The codec provides a versioned format; this class owns validation and
 * stable-ID update semantics. No network service is involved.
 */
class EncodedSongLinkRepository(
    private val storage: SongLinkTextStorage
) : SongLinkRepository {
    override suspend fun getAll(): List<SongLink> = load()

    override suspend fun getById(id: String): SongLink? =
        load().firstOrNull { it.id == id }

    override suspend fun upsert(link: SongLink) {
        require(SongLinkValidator.validate(link).isValid) {
            "Song link failed validation"
        }
        val current = load()
        val updated = if (current.any { it.id == link.id }) {
            current.map { if (it.id == link.id) link else it }
        } else {
            listOf(link) + current
        }
        persist(updated)
    }

    override suspend fun delete(id: String) {
        val current = load()
        if (current.none { it.id == id }) return
        persist(current.filterNot { it.id == id })
    }

    /** Replaces all local links after validating the complete import first. */
    override suspend fun replaceAll(links: List<SongLink>) {
        require(links.all { SongLinkValidator.validate(it).isValid }) {
            "Import contains an invalid song link"
        }
        require(links.map { it.id }.distinct().size == links.size) {
            "Import contains duplicate link IDs"
        }
        persist(links)
    }

    private suspend fun load(): List<SongLink> {
        val decoded = storage.read()?.let(SongLinkCodec::decode) ?: emptyList()
        require(decoded.map { it.id }.distinct().size == decoded.size) {
            "Local data contains duplicate link IDs"
        }
        return decoded
    }

    private suspend fun persist(links: List<SongLink>) {
        storage.write(SongLinkCodec.encode(links))
    }
}
