package com.ded4minside.songlinker.spotify.auth

/** Opens the authorization URL in the user's system browser. */
interface SpotifyAuthorizationLauncher {
    fun openAuthorizationUrl(url: String)
}
