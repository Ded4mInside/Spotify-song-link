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
}
