package com.ded4minside.songlinker.desktop

import com.ded4minside.songlinker.StartupController
import java.io.File
import java.util.Locale

/**
 * Optional per-user Windows logon startup using HKCU Run.
 * It is enabled only in the packaged Song Linker launcher, never in IDE/dev runs.
 */
class WindowsStartupController : StartupController {
    private val executable: File? by lazy {
        if (!System.getProperty("os.name").lowercase(Locale.ROOT).contains("windows")) {
            null
        } else {
            ProcessHandle.current().info().command().orElse(null)
                ?.let(::File)
                ?.takeIf { it.isFile && it.nameWithoutExtension.equals("Song Linker", ignoreCase = true) }
        }
    }

    override val isAvailable: Boolean
        get() = executable != null

    override fun isEnabled(): Boolean {
        if (!isAvailable) return false
        val process = ProcessBuilder(
            "reg.exe", "query",
            "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run",
            "/v", "Song Linker"
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        return process.waitFor() == 0 && output.contains("Song Linker", ignoreCase = true)
    }

    override fun setEnabled(enabled: Boolean) {
        val app = executable ?: error("Launch at sign-in is available only in the installed Windows app.")
        val key = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
        val command = if (enabled) {
            listOf("reg.exe", "add", key, "/v", "Song Linker", "/t", "REG_SZ", "/d", "\"\u0024{app.absolutePath}\"", "/f")
        } else {
            listOf("reg.exe", "delete", key, "/v", "Song Linker", "/f")
        }
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (enabled && exitCode != 0) error("Could not enable launch at sign-in: $output")
        if (!enabled && exitCode != 0 && !output.contains("unable to find", ignoreCase = true)) {
            error("Could not disable launch at sign-in: $output")
        }
    }
}
