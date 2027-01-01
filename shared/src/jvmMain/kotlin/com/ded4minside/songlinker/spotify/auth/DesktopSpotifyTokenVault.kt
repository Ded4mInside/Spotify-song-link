package com.ded4minside.songlinker.spotify.auth

import java.io.File

/**
 * Windows DPAPI protects the token payload for the current Windows user.
 * The plaintext is sent to PowerShell over stdin, never as a process argument.
 */
internal object DesktopSpotifyTokenVault {
    private val file = File(System.getProperty("user.home"), ".song-linker/spotify-tokens.dpapi")
    private val pendingFile = File(System.getProperty("user.home"), ".song-linker/spotify-pending.dpapi")

    fun save(tokens: SpotifyTokens) {
        val payload = listOf(tokens.accessToken, tokens.refreshToken, tokens.expiresAtEpochMillis.toString(), tokens.tokenType, tokens.scope).joinToString("\n")
        val escapedPath = file.absolutePath.replace("'", "''")
        val ps = "$" + "inputText = [Console]::In.ReadToEnd(); " +
            "$" + "secure = ConvertTo-SecureString $" + "inputText -AsPlainText -Force; " +
            "ConvertFrom-SecureString $" + "secure | Set-Content -LiteralPath '$escapedPath' -NoNewline"
        runPowerShell(ps, payload)
    }

    fun read(): SpotifyTokens? {
        if (!file.isFile) return null
        val escapedPath = file.absolutePath.replace("'", "''")
        val ps = "$" + "secure = Get-Content -LiteralPath '$escapedPath' | ConvertTo-SecureString; " +
            "$" + "plain = [System.Net.NetworkCredential]::new('', $" + "secure).Password; " +
            "[Console]::Out.Write($" + "plain)"
        val payload = runPowerShell(ps, null)
        val fields = payload.split("\n", limit = 5)
        if (fields.size != 5) return null
        return SpotifyTokens(fields[0], fields[1], fields[2].toLongOrNull() ?: return null, fields[3], fields[4])
    }

    fun clear() { file.delete() }
    fun savePending(state: String, verifier: String) {
        val escapedPath = pendingFile.absolutePath.replace("'", "''")
        val ps = "$" + "inputText = [Console]::In.ReadToEnd(); " +
            "$" + "secure = ConvertTo-SecureString $" + "inputText -AsPlainText -Force; " +
            "ConvertFrom-SecureString $" + "secure | Set-Content -LiteralPath '$escapedPath' -NoNewline"
        runPowerShell(ps, state + "\n" + verifier)
    }

    fun readPending(): PendingSpotifyAuthorization? {
        if (!pendingFile.isFile) return null
        val escapedPath = pendingFile.absolutePath.replace("'", "''")
        val ps = "$" + "secure = Get-Content -LiteralPath '$escapedPath' | ConvertTo-SecureString; " +
            "$" + "plain = [System.Net.NetworkCredential]::new('', $" + "secure).Password; " +
            "[Console]::Out.Write($" + "plain)"
        val fields = runPowerShell(ps, null).split("\n", limit = 2)
        return if (fields.size == 2) PendingSpotifyAuthorization(fields[0], fields[1]) else null
    }

    fun clearPending() { pendingFile.delete() }


    private fun runPowerShell(script: String, stdin: String?): String {
        file.parentFile?.let { check(it.exists() || it.mkdirs()) }
        val process = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
            .redirectErrorStream(true).start()
        if (stdin != null) process.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(stdin) }
        else process.outputStream.close()
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        check(process.waitFor() == 0) { "Windows protected token storage failed." }
        return output
    }
}
