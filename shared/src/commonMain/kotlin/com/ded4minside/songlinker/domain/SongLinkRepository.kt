package com.ded4minside.songlinker.domain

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
}
