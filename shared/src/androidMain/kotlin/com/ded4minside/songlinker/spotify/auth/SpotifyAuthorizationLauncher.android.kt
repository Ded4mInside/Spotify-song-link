package com.ded4minside.songlinker.spotify.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri

class AndroidSpotifyAuthorizationLauncher(private val activity: Activity) : SpotifyAuthorizationLauncher {
    override fun openAuthorizationUrl(url: String) {
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
