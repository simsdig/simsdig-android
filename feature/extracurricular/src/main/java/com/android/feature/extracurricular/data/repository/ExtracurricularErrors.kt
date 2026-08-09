package com.android.feature.extracurricular.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error strings + retry helper, inlined so the feature carries no dependency on
 * `:data` (matches the :feature:achievement / :feature:lms precedent).
 */
internal object ExtracurricularErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val NOT_FOUND = "Ekstrakurikuler tidak ditemukan"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"
    const val NOT_ADVISOR = "Kamu bukan pembina ekstrakurikuler ini"
    const val MEMBER_NOT_FOUND = "Anggota tidak ditemukan"

    /** A row the student projection handed over: shown, but with no id to address a write to. */
    const val MEMBER_NOT_EDITABLE = "Data anggota belum lengkap, muat ulang halaman"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    /**
     * The server's own copy with its registry code appended (AND-95) — `Data tidak ditemukan
     * (E-100005)` — so a screenshot names one specific refusal instead of a shape of refusal.
     *
     * The shared reader already prefers `errors[]` over the envelope `message`, which is what the
     * 400-only special case here used to do by hand: a validation failure puts English boilerplate
     * ("Invalid request parameters or request body.") at the top level and the Indonesian
     * field-level text in `errors[0]`.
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
