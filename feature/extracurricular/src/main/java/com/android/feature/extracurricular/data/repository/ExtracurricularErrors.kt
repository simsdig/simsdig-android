package com.android.feature.extracurricular.data.repository

import kotlinx.coroutines.delay
import org.json.JSONObject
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

    fun httpError(code: Int): String = "Terjadi kesalahan: $code"

    fun httpErrorWithDetail(code: Int, detail: String?): String {
        if (detail.isNullOrBlank()) return httpError(code)
        return try {
            val json = JSONObject(detail)
            // A validation failure puts English boilerplate ("Invalid request parameters or request
            // body.") in `message` and the field-level Indonesian text in `errors[0]`. Every other
            // error already answers in Indonesian at the top level, so only 400 looks deeper.
            val fieldMessage = if (code == 400) json.firstErrorMessage() else null
            fieldMessage ?: json.optString("message", "").ifBlank { httpError(code) }
        } catch (_: Exception) {
            httpError(code)
        }
    }

    private fun JSONObject.firstErrorMessage(): String? =
        optJSONArray("errors")
            ?.optJSONObject(0)
            ?.optString("message", "")
            ?.takeIf { it.isNotBlank() }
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
