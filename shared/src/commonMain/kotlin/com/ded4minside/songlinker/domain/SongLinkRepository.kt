package com.ded4minside.songlinker.domain

import com.ded4minside.songlinker.domain.SongLinkValidator

/**
 * Persistence boundary for independent song links.
 *
 * Implementations must validate records before writing and preserve the
 * stable link ID when editing. Platform storage belongs in the data layer.
 */
interface SongLinkRepository {
    suspend fun getAll(): List<SongLink>
    suspend fun getById(id: String): SongLink?
    suspend fun upsert(link: SongLink)
    suspend fun delete(id: String)

    /** Replaces the complete link set after validating every record and ID. */
    suspend fun replaceAll(links: List<SongLink>) {
        require(links.all { SongLinkValidator.validate(it).isValid }) { "Backup contains an invalid song link" }
        require(links.map { it.id }.distinct().size == links.size) { "Backup contains duplicate link IDs" }
        getAll().forEach { delete(it.id) }
        links.forEach { upsert(it) }
    }
}
