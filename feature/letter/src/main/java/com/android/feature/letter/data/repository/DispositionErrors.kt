package com.android.feature.letter.data.repository

import com.android.core.common.error.ApiErrorCode

internal object DispositionErrorCodes {
    const val NOT_FOUND = "E-610001"
    const val LETTER_NOT_RECEIVED = "E-610002"
    const val ALREADY_EXISTS = "E-610003"
    const val NOT_PRINCIPAL = "E-610004"
    const val SHEET_REQUIRED = "E-610005"
    const val RECIPIENT_INVALID = "E-610006"
    const val POSITION_VACANT = "E-610007"
    const val RECIPIENT_IS_HOLDER = "E-610008"
    const val DEADLINE_IN_PAST = "E-610009"
    const val NOT_HOLDER = "E-610010"
    const val NOT_OPEN = "E-610011"
    const val NOT_AWAITING_REPLY = "E-610012"
    const val NOT_AWAITING_MEETING = "E-610013"
    const val FILE_INVALID = "E-610014"
    const val ASSIGNEE_INVALID = "E-610015"
    const val ACTION_DENIED = "E-610016"
    const val CHANGED = "E-610017"
}

internal object DispositionMessages {
    const val UPLOAD_TOO_LARGE = "Ukuran berkas melebihi 2 MB"

    private val byCode = listOf(
        DispositionErrorCodes.NOT_FOUND to "Disposisi tidak ditemukan",
        DispositionErrorCodes.LETTER_NOT_RECEIVED to "Surat masuk ini belum diterima, jadi belum bisa didisposisi",
        DispositionErrorCodes.ALREADY_EXISTS to "Surat masuk ini sudah didisposisi",
        DispositionErrorCodes.NOT_PRINCIPAL to
            "Hanya kepala sekolah atau penggantinya yang sedang aktif yang dapat mendisposisi langsung",
        DispositionErrorCodes.SHEET_REQUIRED to "Unggah scan lembar disposisi yang sudah diparaf kepala sekolah",
        DispositionErrorCodes.RECIPIENT_INVALID to
            "Penerima disposisi harus guru atau tenaga kependidikan yang akunnya aktif",
        DispositionErrorCodes.POSITION_VACANT to "Jabatan ini tidak ditemukan atau belum ada pemegangnya",
        DispositionErrorCodes.RECIPIENT_IS_HOLDER to "Penerima baru tidak boleh pemegang disposisi saat ini",
        DispositionErrorCodes.DEADLINE_IN_PAST to "Batas waktu tidak boleh sebelum hari ini",
        DispositionErrorCodes.NOT_HOLDER to "Disposisi ini tidak sedang Anda pegang",
        DispositionErrorCodes.NOT_OPEN to "Disposisi ini sudah ditindaklanjuti dan tidak bisa diubah lagi",
        DispositionErrorCodes.NOT_AWAITING_REPLY to "Disposisi ini tidak sedang menunggu surat balasan",
        DispositionErrorCodes.NOT_AWAITING_MEETING to "Disposisi ini tidak sedang menunggu hasil pertemuan",
        DispositionErrorCodes.FILE_INVALID to
            "Berkas disposisi tidak valid. Unggah ulang berkasnya lalu simpan kembali.",
        DispositionErrorCodes.ASSIGNEE_INVALID to
            "Petugas yang ditugaskan harus guru atau tenaga kependidikan yang akunnya aktif",
        DispositionErrorCodes.ACTION_DENIED to "Anda tidak berhak melakukan tindakan ini pada disposisi",
        DispositionErrorCodes.CHANGED to "Disposisi ini baru saja berubah. Muat ulang halaman lalu coba lagi.",
    )

    /** The Indonesian text for a disposition code, or null for any other code. */
    fun forCode(code: String?): String? =
        byCode.firstOrNull { ApiErrorCode.matches(code, it.first) }?.second
}
