package com.android.feature.letter.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error strings + retry helper. Mirrors the legacy `:data` `ErrorMessages` /
 * `retryWithBackoff` the letter repository used, inlined here so the feature carries no
 * dependency on `:data` (matches the :feature:announcement / :feature:achievement precedent of
 * self-contained repository error copy).
 */
internal object ErrorMessages {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    /**
     * The server's own copy with its registry code appended (AND-95) — `Data tidak ditemukan
     * (E-100005)` — so a screenshot names one specific refusal instead of a shape of refusal.
     */
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
internal suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T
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
