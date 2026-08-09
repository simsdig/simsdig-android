package com.android.feature.attendance.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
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

    /**
     * The request reached the network and nothing came back in time — a different problem from
     * having no connection at all, and it used to wear the same words.
     *
     * Every failure here is an [java.io.IOException], and [CONNECTION_ERROR] was the catch-all for
     * the lot: a server that answers slowly, a stale pooled connection, a truncated body. Telling
     * someone on full signal that their internet is broken sends them to re-check the one thing that
     * is already fine, so a timeout now says whose side is slow and what to do about it.
     */
    const val TIMEOUT_ERROR =
        "Server lama merespons. Jaringan Anda mungkin lambat — coba muat ulang sebentar lagi."
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    /**
     * The server's own explanation for a refusal, with the registry code appended (AND-95):
     * `Foto wajib untuk alasan ini. (E-170012)`.
     *
     * `errors[]` is where the API puts the reason a request was rejected — it's guaranteed non-empty
     * on any error response — and this used to read only `message`, which on a 422 is often just the
     * generic status text. So every validation failure reached the reader as "Terjadi kesalahan: 422"
     * with nothing to act on, and nothing to report either. The generic envelope line is now dropped
     * whenever `errors[]` has something specific to say, rather than prefixed to it.
     */
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 *
 * Two attempts, not three. Every call in this feature is wrapped in this, and the client's socket
 * timeouts are the real multiplier: at three attempts against the shared 30-second timeouts, a
 * single unreachable server held the screen for ~93 seconds before it was allowed to say so — and a
 * pull-to-refresh fires config, history and recap, each paying that separately. The retry exists for
 * the one-off dropped packet, which a second attempt already covers; a server that is genuinely down
 * is not talked round by a third try, it just makes the reader wait longer to be told.
 */
internal suspend fun <T> retryWithBackoff(
    times: Int = 2,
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
