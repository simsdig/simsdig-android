package com.android.feature.qrscan.data.repository

import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.feature.qrscan.domain.model.QrScanRefusal

/**
 * Every way a scan can be refused, turned into something a student can act on.
 *
 * The wording is deliberately not a copy of the server's: Core answers `E-520006` with "Kode QR
 * sudah kedaluwarsa", which reads like a dead end, when the actual instruction is "keep pointing,
 * the next one works". Each code also decides whether the camera keeps running — that decision is
 * the difference between a student re-aiming for half a second and one backing out of the screen.
 *
 * Codes the app has never seen fall through to [fallbackFor], so a refusal Core adds later still
 * shows its own server message instead of a blank error. Matching runs through [ApiErrorCode], so
 * the old `CR-` prefix is still recognised while Core's rename rolls out (AND-94).
 */
internal object QrScanErrors {

    /** Payload unrecognised / not a Core code (400). */
    const val PAYLOAD_UNRECOGNISED = "E-520011"

    /** More than 10 scans a minute from one user (429). */
    const val RATE_LIMITED = "E-520012"

    /** Unknown session — the code parsed but names nothing (400). */
    const val SESSION_UNKNOWN = "E-520005"

    /** The code rotated out before it reached the server (400). The common recoverable case. */
    const val CODE_STALE = "E-520006"

    /** The teacher already closed the session (400). */
    const val SESSION_CLOSED = "E-520009"

    /** The caller is not on that course's roster (400). */
    const val NOT_ENROLLED = "E-520004"

    /** Already recorded for this meeting (409) — a refusal, but the outcome the user wanted. */
    const val ALREADY_RECORDED = "E-520007"

    const val CONNECTION_MESSAGE = "Tidak ada koneksi. Periksa jaringan Anda, lalu arahkan lagi."
    const val UNEXPECTED_MESSAGE = "Kode tidak bisa diproses. Coba arahkan lagi."

    /** How long scanning pauses after the server's rate limit, in seconds. */
    const val RATE_LIMIT_COOLDOWN_SECONDS = 15

    /**
     * Maps an envelope code to a refusal. [serverMessage] is only used for codes this build does
     * not know; [httpCode] decides recoverability in that same case.
     *
     * The wording below replaces the server's, so the code is stamped back on afterwards (AND-95) —
     * a scan that "just does not work" is four different refusals, and the screenshot has to say
     * which.
     */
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

    /**
     * A refusal with no code this build recognises — either a brand-new server code or a transport
     * failure. The server's own message wins when there is one (it is already Indonesian), and the
     * HTTP status decides whether re-aiming can help: an auth/permission/conflict answer will not
     * change on the next frame, anything else might.
     */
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
