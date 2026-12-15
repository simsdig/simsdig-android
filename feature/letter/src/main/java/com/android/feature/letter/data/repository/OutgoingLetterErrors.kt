package com.android.feature.letter.data.repository

import com.android.core.common.error.ApiErrorCode

internal object OutgoingLetterErrorCodes {
    const val NOT_FOUND = "E-620001"
}

internal object OutgoingLetterMessages {
    private val byCode = listOf(
        OutgoingLetterErrorCodes.NOT_FOUND to "Surat keluar tidak ditemukan",
    )

    /** The Indonesian text for an outgoing letter code, or null for any other code. */
    fun forCode(code: String?): String? =
        byCode.firstOrNull { ApiErrorCode.matches(code, it.first) }?.second
}
