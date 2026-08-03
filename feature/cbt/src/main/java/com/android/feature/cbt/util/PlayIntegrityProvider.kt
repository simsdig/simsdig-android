package com.android.feature.cbt.util

import android.content.Context
import android.util.Log
import com.android.feature.cbt.BuildConfig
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

/**
 * Mints a Play Integrity Standard token for an exam attempt start (AND-66) — the one integrity
 * signal in this milestone that a patched APK cannot fake, because the verdict is encrypted by
 * Google Play services on the device and decoded by CR-539 against Google's servers rather than
 * asserted by the app.
 *
 * **Fails open, always.** Every failure path here returns null and the start goes out without a
 * token, which CR-539 accepts and records as "unverified" instead of refusing. That is deliberate
 * and matches the backend contract: a student must not lose an exam slot because Play services
 * happened to be mid-update, because their device has no Play services at all, or because the
 * Cloud project has not been provisioned yet. The decision to refuse belongs to a verdict Google
 * actually decoded, which only ever happens server-side.
 *
 * The token is single-use: Play Integrity clears the verdicts of a token decoded twice, so a start
 * retried after a rejected token must request a fresh one rather than resend this one.
 */
class PlayIntegrityProvider(private val context: Context) {

    // The warm-up handshake is expensive and reusable, the per-request token is neither.
    private val prepareMutex = Mutex()
    private var tokenProvider: StandardIntegrityTokenProvider? = null

    /** True when a Cloud project number has been configured — see the buildConfigField comment. */
    val isConfigured: Boolean get() = CLOUD_PROJECT_NUMBER > 0L

    /**
     * A token bound to [requestHashSource] (the exam + device this start is for, so a token lifted
     * from one attempt doesn't vouch for another), or null if one couldn't be produced in time.
     */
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

    /**
     * The Standard API's warm-up, done once per process and shared by every later request. Its
     * failures are the interesting ones — no Play services, an unlinked Cloud project, an app the
     * Play Console doesn't recognise — and all of them land here rather than at request time.
     */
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

    /**
     * Resumes with null instead of throwing on failure — every caller here treats "no token" and
     * "token errored" identically, and letting a
     * [com.google.android.play.core.integrity.StandardIntegrityException] propagate would turn a
     * fail-open into a crashed exam start.
     */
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

        /** Generous enough for a cold warm-up on a slow connection, short enough that a student
         *  isn't left staring at a spinner — past it the start simply goes out unverified. */
        const val TOKEN_TIMEOUT_MS = 12_000L
    }
}
