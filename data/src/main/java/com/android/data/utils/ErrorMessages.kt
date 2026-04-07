package com.android.data.utils

import org.json.JSONObject

object ErrorMessages {
    const val DATA_NOT_FOUND = "Data tidak ditemukan"
    const val EMPTY_RESPONSE = "Data tidak ditemukan"
    const val SERVER_ERROR = "Terjadi kesalahan server"
    const val CONNECTION_ERROR = "Masalah koneksi internet"
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
    const val SESSION_EXPIRED = "Sesi telah berakhir, silakan login kembali"
    const val ACCESS_DENIED = "Akses ditolak, silakan login kembali"
    const val INVALID_FORMAT = "Format file tidak valid"
    const val CONNECTION_TIMEOUT = "Koneksi timeout, coba lagi"
    const val SIGN_OUT_FAILED = "Gagal keluar, coba lagi"
    const val PARSE_ERROR = "Gagal memproses data"
    const val UPLOAD_FAILED = "Gagal mengunggah gambar"
    const val SESSION_TOKEN_EMPTY = "Token sesi kosong"
    const val SESSION_DATA_MISSING = "Data sesi tidak ditemukan"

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
