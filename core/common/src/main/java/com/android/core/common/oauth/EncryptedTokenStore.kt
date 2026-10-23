package com.android.core.common.oauth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The OAuth tokens at rest, encrypted under an AndroidKeyStore key that never leaves the device and is not in any backup.
 * Every failure returns null (read as signed out). A failed write removes the stale record: the previous refresh token
 * would be presented next launch, read as a replay, and revoke every Android session. Writes go through a temp file.
 */
class EncryptedTokenStore(
    context: Context,
) : TokenStore {

    private val appContext = context.applicationContext

    private val mutex = Mutex()

    private val file: File
        get() = File(appContext.filesDir, "$DIRECTORY/$FILE_NAME")

    override suspend fun save(tokens: OAuthTokens): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val plaintext = encode(tokens)
                val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                    init(Cipher.ENCRYPT_MODE, secretKey(createIfMissing = true))
                }
                val ciphertext = cipher.doFinal(plaintext)
                val iv = cipher.iv

                val target = file
                target.parentFile?.mkdirs()
                // The IV length is written first so the reader never assumes GCM's 12-byte default.
                val staging = File(target.parentFile, "$FILE_NAME.tmp")
                staging.writeBytes(byteArrayOf(iv.size.toByte()) + iv + ciphertext)
                check(staging.renameTo(target)) { "could not move the token record into place" }
            }.onFailure { cause ->
                Log.w(TAG, "could not write the token store, dropping the stale record", cause)
                runCatching { file.delete() }
            }
        }
    }

    override suspend fun load(): OAuthTokens? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val source = file
            if (!source.exists()) return@withLock null

            // Never create a key here: generating one under the same alias would destroy the real key if the KeyStore merely failed to answer.
            // The record stays where it is; deleting it on one flaky launch would turn a flake into a sign-out.
            val key = runCatching { secretKey(createIfMissing = false) }.getOrElse { cause ->
                Log.w(TAG, "the key store could not be read, leaving the session for the next launch", cause)
                return@withLock null
            } ?: run {
                Log.w(TAG, "no key for the stored record, treating the session as signed out")
                return@withLock null
            }

            runCatching {
                val blob = source.readBytes()
                val ivSize = blob.first().toInt()
                val iv = blob.copyOfRange(1, 1 + ivSize)
                val ciphertext = blob.copyOfRange(1 + ivSize, blob.size)

                val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                    init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
                }
                decode(cipher.doFinal(ciphertext))
            }.getOrElse { cause ->
                Log.w(TAG, "token store unreadable, treating the session as signed out", cause)
                runCatching { source.delete() }
                null
            }
        }
    }

    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { file.delete() }
                .onFailure { Log.w(TAG, "could not delete the token store", it) }
        }
    }

    private fun secretKey(createIfMissing: Boolean): SecretKey? {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)
            ?.secretKey
            ?.let { return it }

        if (!createIfMissing) return null

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
        }.generateKey()
    }

    /** Newline-separated rather than JSON: no reflective serialiser on the path every authenticated request waits behind. */
    private fun encode(tokens: OAuthTokens): ByteArray =
        listOf(
            FORMAT_VERSION.toString(),
            tokens.accessToken,
            tokens.refreshToken,
            tokens.expiresAtMillis.toString(),
        ).joinToString(RECORD_SEPARATOR).toByteArray(Charsets.UTF_8)

    private fun decode(plaintext: ByteArray): OAuthTokens? {
        val parts = String(plaintext, Charsets.UTF_8).split(RECORD_SEPARATOR)
        if (parts.size != FIELD_COUNT || parts[0] != FORMAT_VERSION.toString()) return null

        val expiresAt = parts[3].toLongOrNull() ?: return null
        return OAuthTokens(
            accessToken = parts[1],
            refreshToken = parts[2],
            expiresAtMillis = expiresAt,
        )
    }

    private companion object {
        const val TAG = "EncryptedTokenStore"

        const val PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "simsdig.oauth.tokens"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128

        const val DIRECTORY = "auth"
        const val FILE_NAME = "oauth_tokens.bin"

        const val FORMAT_VERSION = 1
        const val RECORD_SEPARATOR = "\n"
        const val FIELD_COUNT = 4
    }
}
