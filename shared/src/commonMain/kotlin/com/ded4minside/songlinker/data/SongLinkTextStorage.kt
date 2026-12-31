package com.ded4minside.songlinker.data

/**
 * Platform-owned storage boundary. Implementations must replace the stored
 * document atomically where the platform supports it.
 */
interface SongLinkTextStorage {
    suspend fun read(): String?
    suspend fun write(value: String)
}
