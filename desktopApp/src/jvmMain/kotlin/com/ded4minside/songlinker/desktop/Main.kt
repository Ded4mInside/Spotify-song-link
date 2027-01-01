package com.ded4minside.songlinker.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.unit.dp
import java.awt.Dimension
import java.awt.BasicStroke
import androidx.compose.ui.window.application
import com.ded4minside.songlinker.App
import com.ded4minside.songlinker.data.EncodedSongLinkRepository
import com.ded4minside.songlinker.data.SongLinkTextStorage
import com.ded4minside.songlinker.spotify.auth.DesktopSpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.DesktopSpotifyAuthorizationLauncher
import com.ded4minside.songlinker.spotify.auth.SpotifyOAuth
import java.awt.Color
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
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
    var windowVisible by remember { mutableStateOf(true) }
    var trayAvailable by remember { mutableStateOf(false) }
    val repository = remember { EncodedSongLinkRepository(DesktopSongLinkStorage()) }
    val spotifySettings = remember { DesktopSpotifyClientSettingsStorage() }
    val monitoringController = remember { DesktopMonitoringController(repository, spotifySettings) }
    val startupController = remember { WindowsStartupController() }

    LaunchedEffect(Unit) {
        runCatching { WindowsUriProtocol.registerIfPackaged() }
    }

    DisposableEffect(Unit) {
        var trayIcon: TrayIcon? = null
        if (SystemTray.isSupported()) {
            val menu = PopupMenu()
            val showItem = MenuItem("Open Song Linker")
            showItem.addActionListener { windowVisible = true }
            val startItem = MenuItem("Start monitoring")
            startItem.addActionListener {
                runCatching { monitoringController.start() }
                    .onFailure { trayIcon?.displayMessage("Song Linker", it.message ?: "Could not start monitoring.", TrayIcon.MessageType.ERROR) }
            }
            val stopItem = MenuItem("Stop monitoring")
            stopItem.addActionListener { monitoringController.stop() }
            val exitItem = MenuItem("Exit")
            exitItem.addActionListener {
                monitoringController.shutdown()
                exitApplication()
            }
            menu.add(showItem)
            menu.addSeparator()
            menu.add(startItem)
            menu.add(stopItem)
            menu.addSeparator()
            menu.add(exitItem)
            val candidate = TrayIcon(createTrayImage(), "Song Linker", menu).apply {
                isImageAutoSize = true
                addActionListener { windowVisible = true }
            }
            runCatching {
                SystemTray.getSystemTray().add(candidate)
                trayIcon = candidate
                trayAvailable = true
            }.onFailure {
                trayIcon = null
                trayAvailable = false
            }
        }
        onDispose {
            monitoringController.shutdown()
            trayIcon?.let { runCatching { SystemTray.getSystemTray().remove(it) } }
        }
    }

    val windowState = rememberWindowState(width = 1100.dp, height = 760.dp)
    if (windowVisible) {
        Window(
            state = windowState,
            onCloseRequest = {
                if (trayAvailable) {
                    windowVisible = false
                } else {
                    monitoringController.shutdown()
                    exitApplication()
                }
            },
            title = "Song Linker"
        ) {
            LaunchedEffect(Unit) { window.minimumSize = Dimension(640, 480) }
            App(
                repository = repository,
                backupController = DesktopSongLinkBackupController(),
                startupController = startupController,
                spotifySettings = spotifySettings,
                authLauncher = DesktopSpotifyAuthorizationLauncher(),
                callbackUri = callbackUri,
                nowMillis = { System.currentTimeMillis() },
                monitoringController = monitoringController
            )
        }
    }
}

private fun createTrayImage(): BufferedImage {
    val image = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    graphics.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
    graphics.color = Color(0x34, 0x56, 0x40)
    graphics.fillRoundRect(1, 1, 30, 30, 10, 10)
    graphics.color = Color.WHITE
    graphics.stroke = BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
    graphics.drawOval(5, 15, 10, 10)
    graphics.drawOval(17, 7, 10, 10)
    graphics.drawLine(14, 17, 18, 14)
    graphics.dispose()
    return image
}
