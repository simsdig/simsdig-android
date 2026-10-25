package com.android.feature.extracurricular.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object ExtracurricularErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val NOT_FOUND = "Ekstrakurikuler tidak ditemukan"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"
    const val NOT_ADVISOR = "Kamu bukan pembina ekstrakurikuler ini"
    const val MEMBER_NOT_FOUND = "Anggota tidak ditemukan"

    const val MEMBER_NOT_EDITABLE = "Data anggota belum lengkap, muat ulang halaman"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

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
