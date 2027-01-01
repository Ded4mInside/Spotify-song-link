package com.ded4minside.songlinker.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.ded4minside.songlinker.App
import com.ded4minside.songlinker.data.EncodedSongLinkRepository
import com.ded4minside.songlinker.data.SongLinkTextStorage
import com.ded4minside.songlinker.spotify.auth.DesktopSpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.DesktopSpotifyAuthorizationLauncher
import com.ded4minside.songlinker.spotify.auth.SpotifyOAuth
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private class DesktopSongLinkStorage : SongLinkTextStorage {
    private val directory = File(System.getProperty("user.home"), ".song-linker")
    private val file = File(directory, "song-links-v1.dat")

    override suspend fun read(): String? =
        if (file.isFile) file.readText(Charsets.UTF_8) else null

    override suspend fun write(value: String) {
        if (!directory.exists() && !directory.mkdirs()) {
            error("Could not create Song Linker data directory")
        }
        val temporary = File(directory, "${file.name}.tmp")
        temporary.writeText(value, Charsets.UTF_8)
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}

fun main(args: Array<String>) = application {
    var callbackUri by remember {
        mutableStateOf(args.firstOrNull { it.substringBefore('?') == SpotifyOAuth.REDIRECT_URI })
    }
    LaunchedEffect(Unit) {
        runCatching { WindowsUriProtocol.registerIfPackaged() }
    }
    val repository = EncodedSongLinkRepository(DesktopSongLinkStorage())
    Window(
        onCloseRequest = ::exitApplication,
        title = "Song Linker"
    ) {
        App(repository = repository, spotifySettings = DesktopSpotifyClientSettingsStorage(), authLauncher = DesktopSpotifyAuthorizationLauncher(), callbackUri = callbackUri, nowMillis = { System.currentTimeMillis() })
    }
}
