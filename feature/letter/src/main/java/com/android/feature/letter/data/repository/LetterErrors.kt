package com.android.feature.letter.data.repository

import com.android.core.common.error.ApiErrorCode
import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object ErrorMessages {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val PARSE_ERROR = "Gagal memproses data"

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    // Appends the registry code so a screenshot names one specific refusal (AND-95).
    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

internal object LetterErrorCodes {
    const val NOT_APPROVER = "E-630012"
    const val NOT_AWAITING_APPROVAL = "E-630013"
    const val ACTION_NOT_APPLICABLE = "E-630014"
    const val TYPE_INVALID = "E-630001"
    const val NOT_ACTIVE_STUDENT = "E-630004"
    const val NOT_ALUMNUS = "E-630005"
    const val NOT_STAFF = "E-630006"
    const val DUPLICATE = "E-630008"
    const val UPLOAD_MISSING = "E-630009"
    const val UPLOAD_UNKNOWN = "E-630010"
    const val DATES_REQUIRED = "E-630011"
    const val ATTACHMENT_INVALID = "E-630025"
    const val RESUBMIT_INVALID_STATUS = "E-350006"
    const val RANGE_REVERSED = "E-350014"
    const val RANGE_TOO_LONG = "E-350015"
    const val TYPE_DISCONTINUED = "E-350017"
    const val CHANGED = "E-350018"
}

internal object LetterMessages {
    private val byCode = listOf(
        LetterErrorCodes.NOT_APPROVER to "Anda bukan penyetuju pengajuan ini",
        LetterErrorCodes.NOT_AWAITING_APPROVAL to "Pengajuan ini tidak sedang menunggu persetujuan",
        LetterErrorCodes.ACTION_NOT_APPLICABLE to "Aksi ini tidak berlaku untuk pengajuan jenis ini",
        LetterErrorCodes.TYPE_INVALID to "Jenis surat ini tidak tersedia",
        LetterErrorCodes.NOT_ACTIVE_STUDENT to "Jenis surat ini hanya untuk murid aktif",
        LetterErrorCodes.NOT_ALUMNUS to "Jenis surat ini hanya untuk alumni",
        LetterErrorCodes.NOT_STAFF to "Jenis surat ini hanya untuk GTK",
        LetterErrorCodes.DUPLICATE to "Pengajuan yang sama masih berjalan. Tunggu sampai selesai sebelum mengajukan lagi",
        LetterErrorCodes.UPLOAD_MISSING to "Dokumen wajib belum diunggah",
        LetterErrorCodes.UPLOAD_UNKNOWN to "Ada lampiran untuk dokumen yang tidak diminta jenis surat ini",
        LetterErrorCodes.DATES_REQUIRED to "Tanggal mulai dan tanggal selesai wajib diisi",
        LetterErrorCodes.ATTACHMENT_INVALID to "Lampiran tidak valid. Unggah ulang berkasnya dari perangkat Anda",
        LetterErrorCodes.RESUBMIT_INVALID_STATUS to "Pengajuan ini tidak bisa dikirim ulang pada statusnya sekarang",
        LetterErrorCodes.RANGE_REVERSED to "Tanggal selesai tidak boleh sebelum tanggal mulai",
        LetterErrorCodes.RANGE_TOO_LONG to "Rentang tanggal maksimal 90 hari",
        LetterErrorCodes.TYPE_DISCONTINUED to "Jenis surat ini sudah tidak digunakan lagi",
        LetterErrorCodes.CHANGED to "Pengajuan sudah berubah sejak Anda membukanya. Muat ulang lalu coba lagi",
    )

    /** The Indonesian text for a request-approval code, or null for any other code. */
    fun forCode(code: String?): String? =
        byCode.firstOrNull { ApiErrorCode.matches(code, it.first) }?.second
}

// Retries only on IOException; anything else is thrown immediately.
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
