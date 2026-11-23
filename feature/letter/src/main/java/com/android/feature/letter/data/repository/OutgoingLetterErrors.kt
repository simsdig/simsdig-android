package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorCode

internal object OutgoingLetterErrorCodes {
    const val NOT_FOUND = "E-620001"
    const val NOT_AWAITING_REVIEW = "E-620009"
    const val NOT_COORDINATOR = "E-620010"
    const val NOT_AWAITING_APPROVAL = "E-620012"
    const val NOT_PRINCIPAL = "E-620013"
    const val ACTION_DENIED = "E-620027"
    const val CHANGED = "E-620028"
}

internal object OutgoingLetterMessages {
    private val byCode = listOf(
        OutgoingLetterErrorCodes.NOT_FOUND to "Surat keluar tidak ditemukan",
        OutgoingLetterErrorCodes.NOT_AWAITING_REVIEW to "Surat ini tidak sedang menunggu pemeriksaan koordinator TAS",
        OutgoingLetterErrorCodes.NOT_COORDINATOR to
            "Hanya koordinator TAS atau penggantinya yang sedang aktif yang dapat memeriksa draf",
        OutgoingLetterErrorCodes.NOT_AWAITING_APPROVAL to "Surat ini tidak sedang menunggu persetujuan kepala sekolah",
        OutgoingLetterErrorCodes.NOT_PRINCIPAL to
            "Hanya kepala sekolah atau penggantinya yang sedang aktif yang dapat menyetujui surat",
        OutgoingLetterErrorCodes.ACTION_DENIED to "Anda tidak dapat melakukan aksi ini pada surat keluar",
        OutgoingLetterErrorCodes.CHANGED to "Surat keluar ini baru saja berubah. Muat ulang halaman lalu coba lagi.",
    )

    /** The Indonesian text for an outgoing letter code, or null for any other code. */
    fun forCode(code: String?): String? =
        byCode.firstOrNull { ApiErrorCode.matches(code, it.first) }?.second
}

/** True when the letter moved under the caller (E-620028), so the screen reloads instead of retrying. */
internal val Resource.Error<*>.isOutgoingLetterChanged: Boolean
    get() = ApiErrorCode.matches(code, OutgoingLetterErrorCodes.CHANGED)
