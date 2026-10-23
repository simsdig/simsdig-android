package com.android.feature.attendance.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object ErrorMessages {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"

    const val TIMEOUT_ERROR =
        "Server lama merespons. Jaringan Anda mungkin lambat — coba muat ulang sebentar lagi."
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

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
