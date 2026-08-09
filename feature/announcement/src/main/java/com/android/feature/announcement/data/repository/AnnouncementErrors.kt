package com.android.feature.announcement.data.repository

import com.android.core.common.error.ApiErrorEnvelope

/**
 * Feature-local error strings. Mirrors the legacy `:data` ErrorMessages the announcement repository
 * used, inlined here so the feature carries no dependency on `:data` (matches the :feature:lms
 * precedent of self-contained repository error copy).
 */
internal object AnnouncementErrors {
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
}
