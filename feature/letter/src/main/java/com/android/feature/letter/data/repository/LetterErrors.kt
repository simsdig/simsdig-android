package com.android.feature.letter.data.repository

import com.android.core.common.error.ApiErrorCode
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

internal object LetterErrorCodes {
    const val NOT_APPROVER = "E-630012"
    const val NOT_AWAITING_APPROVAL = "E-630013"
    const val ACTION_NOT_APPLICABLE = "E-630014"
}

internal object LetterMessages {
    private val byCode = listOf(
        LetterErrorCodes.NOT_APPROVER to "Anda bukan penyetuju pengajuan ini",
        LetterErrorCodes.NOT_AWAITING_APPROVAL to "Pengajuan ini tidak sedang menunggu persetujuan",
        LetterErrorCodes.ACTION_NOT_APPLICABLE to "Aksi ini tidak berlaku untuk pengajuan jenis ini",
    )

    /** The Indonesian text for a request-approval code, or null for any other code. */
    fun forCode(code: String?): String? =
        byCode.firstOrNull { ApiErrorCode.matches(code, it.first) }?.second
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
