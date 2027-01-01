package com.ded4minside.songlinker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ded4minside.songlinker.App
import com.ded4minside.songlinker.BackupController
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

class MainActivity : ComponentActivity(), BackupController {
    private lateinit var createBackupLauncher: ActivityResultLauncher<String>
    private lateinit var openBackupLauncher: ActivityResultLauncher<Array<String>>
    private var pendingBackupContents: String? = null
    private var exportCallback: ((Result<Unit>) -> Unit)? = null
    private var importCallback: ((Result<String>) -> Unit)? = null
    private var callbackUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createBackupLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            val callback = exportCallback.also { exportCallback = null }
            val contents = pendingBackupContents.also { pendingBackupContents = null }
            if (uri == null || contents == null) {
                callback?.invoke(Result.failure(IllegalStateException("Backup export was cancelled.")))
            } else {
                callback?.invoke(runCatching {
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(contents) }
                        ?: error("Could not open the selected backup destination.")
                })
            }
        }
        openBackupLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val callback = importCallback.also { importCallback = null }
            if (uri == null) {
                callback?.invoke(Result.failure(IllegalStateException("Backup import was cancelled.")))
            } else {
                callback?.invoke(runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Could not read the selected backup file.")
                })
            }
        }
        callbackUri = intent?.data?.toString()
        val repository = EncodedSongLinkRepository(AndroidSongLinkStorage(this))
        setContent {
            val monitoringController = remember { AndroidMonitoringController(this@MainActivity) }
            App(backupController = this@MainActivity, repository = repository, spotifySettings = AndroidSpotifyClientSettingsStorage(this@MainActivity), authLauncher = AndroidSpotifyAuthorizationLauncher(this@MainActivity), callbackUri = callbackUri, nowMillis = { System.currentTimeMillis() }, monitoringController = monitoringController)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        callbackUri = intent.data?.toString()
    }

    override fun exportBackup(contents: String, onComplete: (Result<Unit>) -> Unit) {
        if (exportCallback != null) {
            onComplete(Result.failure(IllegalStateException("A backup export is already in progress.")))
            return
        }
        pendingBackupContents = contents
        exportCallback = onComplete
        createBackupLauncher.launch("song-linker-backup.songlink")
    }

    override fun importBackup(onComplete: (Result<String>) -> Unit) {
        if (importCallback != null) {
            onComplete(Result.failure(IllegalStateException("A backup import is already in progress.")))
            return
        }
        importCallback = onComplete
        openBackupLauncher.launch(arrayOf("application/octet-stream", "text/plain", "application/json"))
    }
}
