package com.ded4minside.songlinker.spotify.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object AndroidSpotifyTokenVault {
    private const val alias = "song-linker-spotify-token-key"
    private const val pref = "spotify-protected-tokens"

    fun save(context: Context, tokens: SpotifyTokens) {
        val plain = listOf(tokens.accessToken, tokens.refreshToken, tokens.expiresAtEpochMillis.toString(), tokens.tokenType, tokens.scope).joinToString("\n")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size).putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
        check(context.getSharedPreferences(pref, Context.MODE_PRIVATE).edit()
            .putString("payload", Base64.encodeToString(packed, Base64.NO_WRAP)).commit())
    }

    fun read(context: Context): SpotifyTokens? {
        val encoded = context.getSharedPreferences(pref, Context.MODE_PRIVATE).getString("payload", null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(packed)
        val ivSize = buffer.int
        require(ivSize in 12..16 && buffer.remaining() > ivSize)
        val iv = ByteArray(ivSize).also(buffer::get)
        val encrypted = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        val fields = cipher.doFinal(encrypted).toString(Charsets.UTF_8).split("\n", limit = 5)
        if (fields.size != 5) return null
        return SpotifyTokens(fields[0], fields[1], fields[2].toLong(), fields[3], fields[4])
    }

    fun clear(context: Context) {
        check(context.getSharedPreferences(pref, Context.MODE_PRIVATE).edit().remove("payload").commit())
    }
    fun savePending(context: Context, state: String, verifier: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal((state + "\n" + verifier).toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size).putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
        check(context.getSharedPreferences(pref, Context.MODE_PRIVATE).edit()
            .putString("pending_payload", Base64.encodeToString(packed, Base64.NO_WRAP)).commit())
    }

    fun readPending(context: Context): PendingSpotifyAuthorization? {
        val encoded = context.getSharedPreferences(pref, Context.MODE_PRIVATE).getString("pending_payload", null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(packed)
        val ivSize = buffer.int
        require(ivSize in 12..16 && buffer.remaining() > ivSize)
        val iv = ByteArray(ivSize).also(buffer::get)
        val encrypted = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        val fields = cipher.doFinal(encrypted).toString(Charsets.UTF_8).split("\n", limit = 2)
        if (fields.size != 2) return null
        return PendingSpotifyAuthorization(fields[0], fields[1])
    }

    fun clearPending(context: Context) {
        check(context.getSharedPreferences(pref, Context.MODE_PRIVATE).edit().remove("pending_payload").commit())
    }


    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
