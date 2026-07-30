package com.android.feature.attendance.data.repository

import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.IOException

/**
 * Feature-local error strings + retry helper. Mirrors the legacy `:data` `ErrorMessages` /
 * `retryWithBackoff` the attendance repository used, inlined here so the feature carries no
 * dependency on `:data` (matches the :feature:letter / :feature:achievement precedent of
 * self-contained repository error copy).
 */
internal object ErrorMessages {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = "Terjadi kesalahan: $code"

    /**
     * The server's own explanation for a refusal, envelope message plus field-level detail.
     *
     * `errors[]` is where the API puts the reason a request was rejected — it's guaranteed non-empty
     * on any error response — and this used to read only `message`, which on a 422 is often just the
     * generic status text. So every validation failure reached the reader as "Terjadi kesalahan: 422"
     * with nothing to act on, and nothing to report either.
     */
    fun httpErrorWithDetail(code: Int, detail: String?): String {
        if (detail.isNullOrBlank()) return httpError(code)
        return try {
            val json = JSONObject(detail)
            val envelope = json.optString("message", "").trim()
            val fields = json.optJSONArray("errors")?.let { errors ->
                (0 until errors.length())
                    .mapNotNull { errors.optJSONObject(it)?.optString("message")?.trim()?.ifBlank { null } }
                    .distinct()
            }.orEmpty()

            (listOf(envelope) + fields)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" — ")
                .ifBlank { httpError(code) }
        } catch (_: Exception) {
            httpError(code)
        }
    }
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
