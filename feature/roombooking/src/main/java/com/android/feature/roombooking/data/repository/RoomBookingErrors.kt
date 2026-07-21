package com.android.feature.roombooking.data.repository

import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.IOException

/**
 * Feature-local error strings + retry helper, inlined so the feature carries no dependency on
 * `:data` (matches the :feature:calendar / :feature:extracurricular precedent).
 */
internal object RoomBookingErrors {
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"
    const val NOT_FOUND = "Data tidak ditemukan"

    /** 409: a requested slot overlaps an already-approved booking. */
    const val SLOT_CONFLICT = "Jadwal bentrok dengan peminjaman yang sudah disetujui. Pilih waktu lain."

    /** 403: the account lacks the room-booking permission. */
    const val NO_PERMISSION = "Kamu tidak punya akses untuk meminjam ruangan"

    /** 400: the action isn't valid for the booking's current status (e.g. already processed). */
    const val INVALID_ACTION = "Peminjaman ini tidak bisa dibatalkan"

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

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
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
