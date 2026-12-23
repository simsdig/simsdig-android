package com.android.core.assessment.integrity

import android.content.Context
import android.util.Log
import com.android.core.assessment.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import kotlin.coroutines.resume

class PlayIntegrityProvider(private val context: Context) {

    private val prepareMutex = Mutex()
    private var tokenProvider: StandardIntegrityTokenProvider? = null

    val isConfigured: Boolean get() = CLOUD_PROJECT_NUMBER > 0L

    suspend fun requestToken(requestHashSource: String): String? {
        if (!isConfigured) return null
        return withTimeoutOrNull(TOKEN_TIMEOUT_MS) {
            val provider = prepareTokenProvider() ?: return@withTimeoutOrNull null
            val request = try {
                StandardIntegrityTokenRequest.builder()
                    .setRequestHash(sha256Hex(requestHashSource))
                    .build()
            } catch (e: Exception) {
                Log.w(TAG, "Integrity token request could not be built: ${e.message}")
                return@withTimeoutOrNull null
            }
            provider.request(request).awaitOrNull()?.token()
        }
    }

    private suspend fun prepareTokenProvider(): StandardIntegrityTokenProvider? = prepareMutex.withLock {
        tokenProvider?.let { return@withLock it }

        val task = try {
            IntegrityManagerFactory.createStandard(context).prepareIntegrityToken(
                PrepareIntegrityTokenRequest.builder()
                    .setCloudProjectNumber(CLOUD_PROJECT_NUMBER)
                    .build(),
            )
        } catch (e: Exception) {
            Log.w(TAG, "Play Integrity warm-up unavailable: ${e.message}")
            return@withLock null
        }

        task.awaitOrNull()?.also { tokenProvider = it }
    }

    private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result -> if (continuation.isActive) continuation.resume(result) }
        addOnFailureListener { error ->
            Log.w(TAG, "Play Integrity request failed: ${error.message}")
            if (continuation.isActive) continuation.resume(null)
        }
    }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private companion object {
        const val TAG = "PlayIntegrity"
        val CLOUD_PROJECT_NUMBER: Long = BuildConfig.PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER

        const val TOKEN_TIMEOUT_MS = 12_000L
    }
}
