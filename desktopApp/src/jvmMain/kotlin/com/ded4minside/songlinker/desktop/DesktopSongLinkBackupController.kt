package com.ded4minside.songlinker.desktop

import com.ded4minside.songlinker.BackupController
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

class DesktopSongLinkBackupController : BackupController {
    override fun exportBackup(contents: String, onComplete: (Result<Unit>) -> Unit) {
        val chooser = JFileChooser().apply {
            dialogTitle = "Export Song Linker backup"
            selectedFile = File("song-linker-backup.songlink")
            fileFilter = FileNameExtensionFilter("Song Linker backup (*.songlink)", "songlink")
        }
        if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) {
            onComplete(Result.failure(IllegalStateException("Backup export was cancelled.")))
            return
        }
        onComplete(runCatching {
            var destination = chooser.selectedFile
            if (!destination.name.endsWith(".songlink", ignoreCase = true)) {
                destination = File(destination.parentFile, destination.name + ".songlink")
            }
            val temporary = File(destination.parentFile, destination.name + ".tmp")
            temporary.writeText(contents, Charsets.UTF_8)
            try {
                java.nio.file.Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            } finally {
                if (temporary.exists()) temporary.delete()
            }
        })
    }

    override fun importBackup(onComplete: (Result<String>) -> Unit) {
        val chooser = JFileChooser().apply {
            dialogTitle = "Import Song Linker backup"
            fileFilter = FileNameExtensionFilter("Song Linker backup (*.songlink)", "songlink")
        }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
            onComplete(Result.failure(IllegalStateException("Backup import was cancelled.")))
            return
        }
        onComplete(runCatching { chooser.selectedFile.readText(Charsets.UTF_8) })
    }
}
