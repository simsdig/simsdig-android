package com.android.feature.profile.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error strings and retry helper, inlined so the feature carries no dependency on
 * `:data` (the :feature:calendar precedent).
 */
internal object AccountSecurityErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"

    /** The server's own copy with its registry code appended, `<pesan> (E-xxxxxx)`. */
    fun httpErrorWithDetail(code: Int, detail: String?): String = ApiErrorEnvelope.messageFor(code, detail)
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
internal suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T,
): T {
    var currentDelay = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}
