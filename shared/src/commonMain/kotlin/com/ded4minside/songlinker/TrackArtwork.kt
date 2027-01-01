package com.ded4minside.songlinker

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

internal expect suspend fun loadSpotifyArtwork(url: String): ImageBitmap?

/** Session-only cache. Artwork is displayed in full and is never written to disk. */
private val artworkCache = mutableMapOf<String, ImageBitmap>()

@Composable
internal fun TrackArtwork(url: String?, modifier: Modifier = Modifier.size(44.dp)) {
    var image by remember(url) { mutableStateOf(url?.let { artworkCache[it] }) }
    LaunchedEffect(url) {
        if (url != null && image == null) {
            val loaded = loadSpotifyArtwork(url)
            if (loaded != null) {
                if (artworkCache.size >= 48) artworkCache.remove(artworkCache.keys.first())
                artworkCache[url] = loaded
                image = loaded
            }
        }
    }
    Box(modifier.background(Subtle), contentAlignment = Alignment.Center) {
        val artwork = image
        if (artwork != null) {
            Image(artwork, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Fit)
        } else {
            SongIcon(UiGlyph.DISC, Sage)
        }
    }
}
