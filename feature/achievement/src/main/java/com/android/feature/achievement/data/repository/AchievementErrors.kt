package com.android.feature.achievement.data.repository

import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object AchievementErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)

    private const val ROUTE_ACCESS_DENIED_CODE = "E-100015"

    private const val NOT_MEMBER_CODE = "E-120009"

    const val RECORD_NOT_FOUND_CODE = "E-100011"

    const val VERIFY_NOT_PENDING_CODE = "E-120003"

    /**
     * The code a caller branches on. A 404 that arrives without an envelope still means the row is
     * gone, so it is reported as the registry's not-found code rather than left for the caller to
     * guess from a status.
     */
    fun actionCode(httpCode: Int, envelope: ApiErrorEnvelope): String? =
        envelope.code ?: RECORD_NOT_FOUND_CODE.takeIf { httpCode == HTTP_NOT_FOUND }

    /**
     * A 403 on the detail route. Deliberately says the row is out of reach rather than absent —
     * "tidak ditemukan" would tell a participant their own achievement had been deleted.
     */
    const val DETAIL_FORBIDDEN =
        "Prestasi ini hanya bisa dibuka oleh pesertanya atau verifikator."

    const val DETAIL_NOT_FOUND = "Prestasi tidak ditemukan atau sudah dihapus."

    fun detailError(httpCode: Int, body: String?): String {
        val envelope = ApiErrorEnvelope.parse(body)
        val errorCode = envelope.errors.firstOrNull()?.code

        val fixed = when {
            ApiErrorCode.matches(errorCode, NOT_MEMBER_CODE) -> DETAIL_FORBIDDEN
            ApiErrorCode.matches(errorCode, ROUTE_ACCESS_DENIED_CODE) -> DETAIL_FORBIDDEN
            ApiErrorCode.matches(errorCode, RECORD_NOT_FOUND_CODE) -> DETAIL_NOT_FOUND
            errorCode != null -> null
            httpCode == HTTP_FORBIDDEN -> DETAIL_FORBIDDEN
            httpCode == HTTP_NOT_FOUND -> DETAIL_NOT_FOUND
            else -> null
        }

        return fixed?.let { ApiError.withCode(it, errorCode) ?: it }
            ?: envelope.displayMessage(httpError(httpCode))
    }

    fun isDetailForbidden(message: String?): Boolean =
        message != null && (message == DETAIL_FORBIDDEN || message.startsWith("$DETAIL_FORBIDDEN ("))

    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_NOT_FOUND = 404
}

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
