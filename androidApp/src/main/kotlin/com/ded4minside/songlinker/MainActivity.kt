package com.ded4minside.songlinker

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ded4minside.songlinker.App
import com.ded4minside.songlinker.data.EncodedSongLinkRepository
import com.ded4minside.songlinker.data.SongLinkTextStorage
import com.ded4minside.songlinker.spotify.auth.AndroidSpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.AndroidSpotifyAuthorizationLauncher
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private class AndroidSongLinkStorage(context: Context) : SongLinkTextStorage {
    private val file = File(context.applicationContext.filesDir, "song-links-v1.dat")

    override suspend fun read(): String? =
        if (file.isFile) file.readText(Charsets.UTF_8) else null

    override suspend fun write(value: String) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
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

class MainActivity : ComponentActivity() {
    private var callbackUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        callbackUri = intent?.data?.toString()
        val repository = EncodedSongLinkRepository(AndroidSongLinkStorage(this))
        setContent {
            App(repository = repository, spotifySettings = AndroidSpotifyClientSettingsStorage(this@MainActivity), authLauncher = AndroidSpotifyAuthorizationLauncher(this@MainActivity), callbackUri = callbackUri, nowMillis = { System.currentTimeMillis() }, monitoringController = AndroidMonitoringController(this@MainActivity))
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        callbackUri = intent.data?.toString()
    }
}
