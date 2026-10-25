package com.android.feature.qrscan.data.repository

import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.feature.qrscan.domain.model.QrScanRefusal

internal object QrScanErrors {

    const val PAYLOAD_UNRECOGNISED = "E-520011"

    const val RATE_LIMITED = "E-520012"

    const val SESSION_UNKNOWN = "E-520005"

    const val CODE_STALE = "E-520006"

    const val SESSION_CLOSED = "E-520009"

    const val NOT_ENROLLED = "E-520004"

    const val ALREADY_RECORDED = "E-520007"

    const val CONNECTION_MESSAGE = "Tidak ada koneksi. Periksa jaringan Anda, lalu arahkan lagi."
    const val UNEXPECTED_MESSAGE = "Kode tidak bisa diproses. Coba arahkan lagi."

    const val RATE_LIMIT_COOLDOWN_SECONDS = 15

    fun refusalFor(code: String?, serverMessage: String?, httpCode: Int?): QrScanRefusal =
        rawRefusalFor(code, serverMessage, httpCode).withCode(code)

    private fun QrScanRefusal.withCode(code: String?): QrScanRefusal =
        copy(message = ApiError.withCode(message, code) ?: message)

    private fun rawRefusalFor(code: String?, serverMessage: String?, httpCode: Int?): QrScanRefusal = when {
        ApiErrorCode.matches(code, PAYLOAD_UNRECOGNISED) -> QrScanRefusal(
            code = code,
            message = "Kode ini bukan kode SIMSDIG. Arahkan ke kode dari layar guru.",
            recoverable = true,
        )

        ApiErrorCode.matches(code, RATE_LIMITED) -> QrScanRefusal(
            code = code,
            message = "Terlalu sering memindai. Tunggu sebentar, lalu arahkan lagi.",
            recoverable = true,
            cooldownSeconds = RATE_LIMIT_COOLDOWN_SECONDS,
        )

        ApiErrorCode.matches(code, SESSION_UNKNOWN) -> QrScanRefusal(
            code = code,
            message = "Kode ini tidak dikenali server. Pastikan kodenya dari layar guru.",
            recoverable = true,
        )

        ApiErrorCode.matches(code, CODE_STALE) -> QrScanRefusal(
            code = code,
            message = "Kode sudah berganti. Tetap arahkan ke layar, kode berikutnya akan terbaca.",
            recoverable = true,
        )

        ApiErrorCode.matches(code, SESSION_CLOSED) -> QrScanRefusal(
            code = code,
            message = "Sesi ini sudah ditutup guru. Minta guru Anda mencatatnya secara manual.",
            recoverable = false,
        )

        ApiErrorCode.matches(code, NOT_ENROLLED) -> QrScanRefusal(
            code = code,
            message = "Anda tidak terdaftar di kelas ini, jadi kode ini tidak berlaku untuk Anda.",
            recoverable = false,
        )

        ApiErrorCode.matches(code, ALREADY_RECORDED) -> QrScanRefusal(
            code = code,
            message = "Sudah tercatat sebelumnya — tidak perlu memindai lagi.",
            recoverable = false,
            alreadyDone = true,
        )

        else -> fallbackFor(serverMessage, httpCode)
    }

    fun fallbackFor(serverMessage: String?, httpCode: Int?): QrScanRefusal = QrScanRefusal(
        code = null,
        message = serverMessage?.takeIf { it.isNotBlank() } ?: messageForHttp(httpCode),
        recoverable = when (httpCode) {
            401, 403, 409 -> false
            else -> true
        },
        cooldownSeconds = if (httpCode == 429) RATE_LIMIT_COOLDOWN_SECONDS else 0,
    )

    private fun messageForHttp(httpCode: Int?): String = when (httpCode) {
        401 -> "Sesi telah berakhir, silakan login kembali."
        403 -> "Akun Anda tidak berhak memindai kode ini."
        429 -> "Terlalu sering memindai. Tunggu sebentar, lalu arahkan lagi."
        in 500..599 -> "Server sedang bermasalah. Coba arahkan lagi sebentar lagi."
        null -> CONNECTION_MESSAGE
        else -> UNEXPECTED_MESSAGE
    }
}
