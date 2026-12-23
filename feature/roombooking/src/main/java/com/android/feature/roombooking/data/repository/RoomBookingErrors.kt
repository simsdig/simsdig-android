package com.android.feature.roombooking.data.repository

import com.android.core.common.error.ApiErrorEnvelope
import kotlinx.coroutines.delay
import java.io.IOException

internal object RoomBookingErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"
    const val NOT_FOUND = "Data tidak ditemukan"

    const val SLOT_CONFLICT = "Jadwal bentrok dengan peminjaman yang sudah disetujui. Pilih waktu lain."

    const val USER_UNKNOWN = "Gagal memuat data pengguna, peminjaman tidak dapat ditampilkan"

    const val NO_SLOTS = "Rentang tanggal tidak valid"

    const val NO_PERMISSION = "Kamu tidak punya akses untuk meminjam ruangan"

    const val INVALID_ACTION = "Peminjaman ini tidak bisa dibatalkan"

    /**
     * A clash on create is `400` + `errors[]`, not `409`. The `_root` entries name who holds the room
     * and when, the only hint of which day clashed in a multi-day request, so they are shown verbatim.
     */
    fun createBookingError(code: Int, detail: String?): String {
        val conflicts = rootMessages(detail)
        return when {
            conflicts.isEmpty() -> if (code == 409) SLOT_CONFLICT else httpErrorWithDetail(code, detail)
            conflicts.size == 1 -> conflicts.first()
            // One line plus a count: the whole request is rejected either way, and a toast per day
            // would run off the screen.
            else -> "${conflicts.first()} (dan ${conflicts.size - 1} hari lain juga bentrok)"
        }
    }

    private fun rootMessages(detail: String?): List<String> =
        ApiErrorEnvelope.parse(detail).rootErrors.mapNotNull { it.display() }

    fun httpError(code: Int): String = ApiErrorEnvelope.httpError(code)

    fun httpErrorWithDetail(code: Int, detail: String?): String =
        ApiErrorEnvelope.messageFor(code, detail)
}

internal suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T,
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
