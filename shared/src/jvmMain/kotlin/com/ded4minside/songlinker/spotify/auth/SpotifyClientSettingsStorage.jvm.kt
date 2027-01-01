package com.ded4minside.songlinker.spotify.auth

import java.io.File

class DesktopSpotifyClientSettingsStorage : SpotifyClientSettingsStorage {
    private val file = File(System.getProperty("user.home"), ".song-linker/spotify-client-id.txt")
    override suspend fun readClientId(): String? = if (file.isFile) file.readText(Charsets.UTF_8).trim().ifEmpty { null } else null
    override suspend fun writeClientId(clientId: String) {
        val directory = file.parentFile
        check(directory.exists() || directory.mkdirs()) { "Could not create Song Linker settings directory." }
        val temporary = File(directory, file.name + ".tmp")
        temporary.writeText(clientId, Charsets.UTF_8)
        check(temporary.renameTo(file) || run {
            file.delete()
            temporary.renameTo(file)
        }) { "Could not save Spotify Client ID." }
    }
    override suspend fun savePendingAuthorization(state: String, verifier: String) {
        val directory = file.parentFile
        check(directory.exists() || directory.mkdirs())
        File(directory, "spotify-pending-auth.txt").writeText(state + "\\n" + verifier, Charsets.UTF_8)
    }
    override suspend fun readPendingAuthorization(): PendingSpotifyAuthorization? {
        val pending = File(file.parentFile, "spotify-pending-auth.txt")
        if (!pending.isFile) return null
        val fields = pending.readText(Charsets.UTF_8).split("\\n", limit = 2)
        return if (fields.size == 2) PendingSpotifyAuthorization(fields[0], fields[1]) else null
    }
    override suspend fun clearPendingAuthorization() {
        File(file.parentFile, "spotify-pending-auth.txt").delete()
    }
    override suspend fun saveTokens(tokens: SpotifyTokens) = DesktopSpotifyTokenVault.save(tokens)
    override suspend fun readTokens(): SpotifyTokens? = DesktopSpotifyTokenVault.read()
    override suspend fun clearTokens() = DesktopSpotifyTokenVault.clear()
}
