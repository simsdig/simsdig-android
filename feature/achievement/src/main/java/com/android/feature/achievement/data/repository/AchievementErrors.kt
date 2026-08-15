package com.android.feature.achievement.data.repository

import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Feature-local error strings + retry helper. Mirrors the legacy `:data` `ErrorMessages` /
 * `retryWithBackoff` the achievement repository used, inlined here so the feature carries no
 * dependency on `:data` (matches the :feature:announcement / :feature:lms precedent of
 * self-contained repository error copy).
 */
internal object AchievementErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    /**
     * The server's own copy with its registry code appended (AND-95) — `Data tidak ditemukan
     * (E-100005)` — so a screenshot names one specific refusal instead of a shape of refusal.
     */
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)

    /* --- Reading one achievement (CR-730) ------------------------------------------------- */

    /** `E-100015` (403): the account holds neither `submit:achievement` nor `verify:achievement`. */
    private const val ROUTE_ACCESS_DENIED_CODE = "E-100015"

    /** `E-120009` (403): the row exists, but the reader is neither a participant nor a verifier. */
    private const val NOT_MEMBER_CODE = "E-120009"

    /** `E-100011` (404, Prisma P2025): there is no achievement with that id. */
    private const val RECORD_NOT_FOUND_CODE = "E-100011"

    /**
     * A 403 on the detail route. Deliberately says the row is out of reach rather than absent —
     * "tidak ditemukan" would tell a participant their own achievement had been deleted.
     */
    const val DETAIL_FORBIDDEN =
        "Prestasi ini hanya bisa dibuka oleh pesertanya atau verifikator."

    /** A 404 on the detail route: the achievement really is gone. */
    const val DETAIL_NOT_FOUND = "Prestasi tidak ditemukan atau sudah dihapus."

    /**
     * What to show for a failed detail read.
     *
     * Recognition follows the registry code, never the status: Core states the status is transport
     * metadata, and the two refusals that matter here — no permission at all, and a permission that
     * does not reach *this* row — share 403 while meaning different things to the reader. The status
     * comparisons below are only the fallback for a body with no `errors[]` at all (a proxy's own
     * error page, say).
     */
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

    /**
     * True when a `Resource.Error` message is [DETAIL_FORBIDDEN], so the screen can render a
     * permission refusal instead of an empty-handed one.
     *
     * Not `==`: the code suffix is stamped on every message (AND-95), so what reaches the caller is
     * `Prestasi ini hanya bisa dibuka … (E-120009)`. Matching the head is exact without being
     * brittle about which of the two 403 codes arrived. Mirrors `CbtErrors.isFixedMessage` (AND-96).
     */
    fun isDetailForbidden(message: String?): Boolean =
        message != null && (message == DETAIL_FORBIDDEN || message.startsWith("$DETAIL_FORBIDDEN ("))

    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_NOT_FOUND = 404
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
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
