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
 * The OAuth access and refresh tokens, at rest, encrypted under a key that cannot leave the device.
 *
 * **Why not the existing DataStore.** `auth_preferences` stores its values as plaintext protobuf.
 * On a rooted or backed-up device the session token is simply readable, and a refresh token is
 * worth far more than the session token it replaces: it is valid for 30 days and mints new access
 * tokens on demand.
 *
 * **Why not Jetpack `security-crypto`.** `EncryptedSharedPreferences` has been deprecated since
 * 1.1.0-alpha07 with no replacement, and it wraps the same AndroidKeyStore primitives used here.
 * Taking the dependency would buy a deprecated API and no security the KeyStore does not already
 * give.
 *
 * **What a restore on another device sees.** The key is generated inside the AndroidKeyStore and is
 * never exported, so it is not in any backup. A ciphertext restored next to a missing key fails to
 * decrypt, and [load] answers null — which the caller reads as "signed out". The file is also
 * excluded from Auto Backup outright (`backup_rules.xml`, `data_extraction_rules.xml`), so this is
 * the second of two independent guarantees, not the only one.
 *
 * Every failure path is deliberately silent about the cause to the caller and returns null. There
 * is exactly one useful reaction to unreadable tokens, and it is to sign in again.
 *
 * **What a failed write must not leave behind.** A refresh rotates the pair on the server before
 * it is written here. If the write then fails, the record on disk still holds the *previous*
 * refresh token — which the next launch would present, and which the server reads as a replay:
 * it revokes the whole family, signing the user out of every Android device they own. So a write
 * that fails takes the stale record with it, and the write itself goes through a temporary file so
 * a crash mid-way leaves either the old record or the new one, never half of each.
 */
class EncryptedTokenStore(
    context: Context,
) : TokenStore {

    private val appContext = context.applicationContext

    /** Serialises read-modify-write, so a refresh landing during a sign-out cannot interleave. */
    private val mutex = Mutex()

    private val file: File
        get() = File(appContext.filesDir, "$DIRECTORY/$FILE_NAME")

    /** Replaces whatever was stored. There is only ever one session on the device. */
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
                // IV length is written first so the reader never has to assume GCM's 12-byte
                // default, which a future provider is free to change.
                val staging = File(target.parentFile, "$FILE_NAME.tmp")
                staging.writeBytes(byteArrayOf(iv.size.toByte()) + iv + ciphertext)
                check(staging.renameTo(target)) { "could not move the token record into place" }
            }.onFailure { cause ->
                Log.w(TAG, "could not write the token store, dropping the stale record", cause)
                runCatching { file.delete() }
            }
        }
    }

    /**
     * The stored tokens, or null when there are none, or none that can still be decrypted.
     *
     * A record that fails to open is deleted: a restored backup, a reinstall that dropped the key,
     * or a corrupted write, none of them recoverable. A KeyStore that could not be *asked* is a
     * different case — the AndroidKeyStore is known to fail transiently on some devices — and there
     * the record is left alone, so a bad moment costs one launch rather than the session.
     */
    override suspend fun load(): OAuthTokens? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val source = file
            if (!source.exists()) return@withLock null

            // Never created here. A key that is missing at read time cannot open this record
            // whatever happens next, and generating one under the same alias would destroy the
            // real key if the KeyStore had merely failed to answer. The record is left where it
            // is either way: it is a few bytes, the next sign-in overwrites it, and deleting it
            // on a KeyStore that answered "nothing" for one launch would turn a flake into a
            // sign-out.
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

    /** Sign-out, and the only correct reaction to a refresh the server refuses. */
    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { file.delete() }
                .onFailure { Log.w(TAG, "could not delete the token store", it) }
        }
    }

    /**
     * The AndroidKeyStore key, created on first write. A read that finds no key gets null: the
     * record it would decrypt was sealed under a key that no longer exists.
     *
     * `setUserAuthenticationRequired` is left off on purpose: requiring a device credential would
     * make every background refresh fail on a locked phone, and the offline attendance queue runs
     * in exactly that state. The protection this key provides is that it cannot be extracted, not
     * that it is gated behind a fingerprint.
     */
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

    /**
     * A newline-separated record rather than JSON: three fields, none of which may contain a
     * newline, so a parser is a `split`. Adding Gson here would put a reflective serialiser on the
     * path that every authenticated request waits behind.
     */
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

        /** Kept out of `datastore/` so one backup rule can exclude each for its own reason. */
        const val DIRECTORY = "auth"
        const val FILE_NAME = "oauth_tokens.bin"

        /** Bumped only if [encode] changes shape; an older record then fails [decode] and is dropped. */
        const val FORMAT_VERSION = 1
        const val RECORD_SEPARATOR = "\n"
        const val FIELD_COUNT = 4
    }
}
