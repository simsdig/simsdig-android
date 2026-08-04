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

    /** A requested slot overlaps an already-approved booking, with no detail on which one. */
    const val SLOT_CONFLICT = "Jadwal bentrok dengan peminjaman yang sudah disetujui. Pilih waktu lain."

    /** Guard for a create request with nothing to book (an inverted or unparseable date range). */
    const val NO_SLOTS = "Rentang tanggal tidak valid"

    /** 403: the account lacks the room-booking permission. */
    const val NO_PERMISSION = "Kamu tidak punya akses untuk meminjam ruangan"

    /** 400: the action isn't valid for the booking's current status (e.g. already processed). */
    const val INVALID_ACTION = "Peminjaman ini tidak bisa dibatalkan"

    /**
     * A clash on create comes back as `400` + `errors[]`, not `409`. The `_root` entries already name
     * who holds the room and when ("… sudah memesan ruang pada 5 Agustus 2026, pukul 08.00–10.00") —
     * with a multi-day request those are the only thing that says *which* day clashed, so they're
     * shown verbatim. The sibling startTime/endTime/dateStart entries only restate it per field and
     * are dropped rather than repeated.
     */
    fun createBookingError(code: Int, detail: String?): String {
        val conflicts = rootMessages(detail)
        return when {
            conflicts.isEmpty() -> if (code == 409) SLOT_CONFLICT else httpErrorWithDetail(code, detail)
            conflicts.size == 1 -> conflicts.first()
            // Kept to one line plus a count: the whole request is rejected either way, and a toast
            // listing every clashing day would run off the screen.
            else -> "${conflicts.first()} (dan ${conflicts.size - 1} hari lain juga bentrok)"
        }
    }

    private fun rootMessages(detail: String?): List<String> {
        if (detail.isNullOrBlank()) return emptyList()
        return try {
            val errors = JSONObject(detail).optJSONArray("errors") ?: return emptyList()
            (0 until errors.length()).mapNotNull { index ->
                val item = errors.optJSONObject(index) ?: return@mapNotNull null
                if (item.optString("field") != "_root") return@mapNotNull null
                item.optString("message").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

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
