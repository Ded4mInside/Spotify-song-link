package com.ded4minside.songlinker

/**
 * Platform file-picker boundary for portable Song Linker link backups.
 * The backup payload contains song-link data only, never Spotify credentials.
 */
interface BackupController {
    fun exportBackup(contents: String, onComplete: (Result<Unit>) -> Unit)
    fun importBackup(onComplete: (Result<String>) -> Unit)
}
