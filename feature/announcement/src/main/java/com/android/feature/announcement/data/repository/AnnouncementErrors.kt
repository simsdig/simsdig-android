package com.android.feature.announcement.data.repository

import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope

internal object AnnouncementErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    /** Core's CONTENT_POST_NOT_FOUND: deleted, not yet published, or not addressed to the reader. */
    const val POST_NOT_FOUND_CODE = "E-240003"

    const val RECORD_NOT_FOUND_CODE = "E-100011"

    /**
     * Only Core's own codes mean the post is gone. A bare 404 may be a captive portal, a filtering proxy
     * or a school's older Core without the by-id route, and must not tell the reader the post was deleted.
     */
    fun isNotFound(code: String?): Boolean =
        ApiErrorCode.matches(code, POST_NOT_FOUND_CODE) || ApiErrorCode.matches(code, RECORD_NOT_FOUND_CODE)

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    // Appends the registry code so a screenshot names one specific refusal (AND-95).
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}
