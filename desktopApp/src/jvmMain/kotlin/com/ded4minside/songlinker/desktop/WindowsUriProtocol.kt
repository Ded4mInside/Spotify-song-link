package com.ded4minside.songlinker.desktop

import java.io.File
import java.util.Locale

/**
 * Registers the songlinker:// URL protocol for the current Windows user.
 * The handler points at the packaged launcher and passes the callback URI
 * as a single quoted argument. Registration is per-user and needs no admin.
 */
internal object WindowsUriProtocol {
    fun registerIfPackaged() {
        if (!System.getProperty("os.name").lowercase(Locale.ROOT).contains("windows")) return
        val executable = ProcessHandle.current().info().command().orElse(null) ?: return
        val exeFile = File(executable)
        if (!exeFile.isFile || !exeFile.nameWithoutExtension.equals("Song Linker", ignoreCase = true)) return
        val command = "\"" + exeFile.absolutePath + "\" \"%1\""
        add("HKCU\\Software\\Classes\\songlinker", "/ve", "/d", "URL:Song Linker Protocol")
        add("HKCU\\Software\\Classes\\songlinker", "/v", "URL Protocol", "/d", "")
        add("HKCU\\Software\\Classes\\songlinker\\shell\\open\\command", "/ve", "/d", command)
    }

    private fun add(key: String, vararg args: String) {
        val process = ProcessBuilder(listOf("reg.exe", "add", key) + args + "/f")
            .redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        check(process.waitFor() == 0) { "Could not register Song Linker URL protocol: $output" }
    }
}
