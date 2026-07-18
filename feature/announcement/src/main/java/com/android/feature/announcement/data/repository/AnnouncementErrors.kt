package com.android.feature.announcement.data.repository

import org.json.JSONObject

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

    fun httpError(code: Int): String = "Terjadi kesalahan: $code"

    fun httpErrorWithDetail(code: Int, detail: String?): String {
        if (detail.isNullOrBlank()) return httpError(code)
        return try {
            val json = JSONObject(detail)
            json.optString("message", "").ifBlank { httpError(code) }
        } catch (_: Exception) {
            httpError(code)
        }
    }
}
