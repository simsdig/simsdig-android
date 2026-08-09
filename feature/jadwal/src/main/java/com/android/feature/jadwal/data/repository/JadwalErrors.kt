package com.android.feature.jadwal.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error strings + retry helper, inlined so the feature carries no dependency on
 * `:data` (matches the :feature:calendar / :feature:extracurricular precedent).
 */
internal object JadwalErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"

    /**
     * The timetable can't be read until we know whose it is — showing another rombel's periods is
     * worse than showing none, so the read fails instead of falling back to the whole school.
     */
    const val SCOPE_UNRESOLVED = "Gagal memuat data pengguna, jadwal tidak dapat ditampilkan"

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
