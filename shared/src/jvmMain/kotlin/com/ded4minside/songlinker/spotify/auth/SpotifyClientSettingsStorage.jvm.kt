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
    override suspend fun savePendingAuthorization(state: String, verifier: String) =
        DesktopSpotifyTokenVault.savePending(state, verifier)
    override suspend fun readPendingAuthorization(): PendingSpotifyAuthorization? =
        DesktopSpotifyTokenVault.readPending()
    override suspend fun clearPendingAuthorization() = DesktopSpotifyTokenVault.clearPending()
    override suspend fun saveTokens(tokens: SpotifyTokens) = DesktopSpotifyTokenVault.save(tokens)
    override suspend fun readTokens(): SpotifyTokens? = DesktopSpotifyTokenVault.read()
    override suspend fun clearTokens() = DesktopSpotifyTokenVault.clear()

    private val themeFile = File(System.getProperty("user.home"), ".song-linker/theme.txt")
    override suspend fun readTheme(): String? = if (themeFile.isFile) themeFile.readText(Charsets.UTF_8).trim().ifEmpty { null } else null
    override suspend fun writeTheme(theme: String) {
        val directory = themeFile.parentFile
        check(directory.exists() || directory.mkdirs()) { "Could not create Song Linker settings directory." }
        val temporary = File(directory, themeFile.name + ".tmp")
        temporary.writeText(theme, Charsets.UTF_8)
        check(temporary.renameTo(themeFile) || run { themeFile.delete(); temporary.renameTo(themeFile) }) { "Could not save appearance preference." }
    }
    private val intervalFile = File(System.getProperty("user.home"), ".song-linker/poll-interval.txt")
    override suspend fun readPollingIntervalSeconds(): Int? = if (intervalFile.isFile) intervalFile.readText(Charsets.UTF_8).trim().toIntOrNull() else null
    override suspend fun writePollingIntervalSeconds(seconds: Int) {
        require(seconds in 5..30)
        val directory = intervalFile.parentFile
        check(directory.exists() || directory.mkdirs()) { "Could not create Song Linker settings directory." }
        val temporary = File(directory, intervalFile.name + ".tmp")
        temporary.writeText(seconds.toString(), Charsets.UTF_8)
        check(temporary.renameTo(intervalFile) || run { intervalFile.delete(); temporary.renameTo(intervalFile) }) { "Could not save monitoring interval." }
    }
}
