package com.ded4minside.songlinker

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import javax.imageio.ImageIO
import java.io.ByteArrayInputStream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

internal actual suspend fun loadSpotifyArtwork(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        val target = URL(url)
        val host = target.host.lowercase()
        if (target.protocol != "https" || target.userInfo != null ||
            (target.port != -1 && target.port != 443) ||
            !(host == "scdn.co" || host.endsWith(".scdn.co") ||
                host == "spotifycdn.com" || host.endsWith(".spotifycdn.com"))
        ) return@withContext null
        val connection = (target.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = false
        }
        try {
            if (connection.responseCode != 200 || connection.contentLengthLong > 2_000_000L) {
                return@withContext null
            }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > 2_000_000) return@withContext null
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            ImageIO.read(ByteArrayInputStream(bytes))?.toComposeImageBitmap()
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        null
    }
}
