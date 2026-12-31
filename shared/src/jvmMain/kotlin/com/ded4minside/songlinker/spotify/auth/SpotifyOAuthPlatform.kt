package com.ded4minside.songlinker.spotify.auth

import java.security.MessageDigest
import java.security.SecureRandom

internal actual fun SpotifyOAuth.secureRandomBytes(size: Int): ByteArray =
    ByteArray(size).also { SecureRandom().nextBytes(it) }

internal actual fun SpotifyOAuth.sha256(input: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(input)
