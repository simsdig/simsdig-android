package com.android.feature.letter.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object ErrorMessages {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    // Appends the registry code so a screenshot names one specific refusal (AND-95).
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

// Retries only on IOException; anything else is thrown immediately.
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
