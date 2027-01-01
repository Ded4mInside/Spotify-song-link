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

    /** Moves a link within the displayed order. A boundary move is a no-op. */
    suspend fun move(id: String, offset: Int) {
        val links = getAll().toMutableList()
        val from = links.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = from + offset
        if (to !in links.indices || from == to) return
        links.add(to, links.removeAt(from))
        replaceAll(links)
    }

    /** Replaces the complete link set after validating every record and ID. */
    suspend fun replaceAll(links: List<SongLink>) {
        require(links.all { SongLinkValidator.validate(it).isValid }) { "Backup contains an invalid song link" }
        require(links.map { it.id }.distinct().size == links.size) { "Backup contains duplicate link IDs" }
        getAll().forEach { delete(it.id) }
        links.forEach { upsert(it) }
    }
}
