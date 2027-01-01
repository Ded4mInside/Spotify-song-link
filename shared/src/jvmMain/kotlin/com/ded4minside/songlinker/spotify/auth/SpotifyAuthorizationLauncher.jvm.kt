package com.ded4minside.songlinker.spotify.auth

import java.awt.Desktop
import java.net.URI

class DesktopSpotifyAuthorizationLauncher : SpotifyAuthorizationLauncher {
    override fun openAuthorizationUrl(url: String) {
        check(Desktop.isDesktopSupported()) { "A system browser is not available." }
        Desktop.getDesktop().browse(URI(url))
    }
}
