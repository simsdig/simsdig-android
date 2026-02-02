package com.android.domain.model.letter

enum class LetterType(val label: String, val route: String) {
    SURAT_TUGAS("Surat Tugas", "surat_tugas"),
    SURAT_IZIN_KELUAR("Surat Izin Keluar", "surat_izin_keluar"),
    SURAT_DISPENSASI("Surat Dispensasi", "surat_dispensasi"),
    SURAT_KET_AKTIF("Surat Keterangan Aktif", "surat_ket_aktif"),
    SURAT_REKOMENDASI("Surat Rekomendasi", "surat_rekomendasi"),
    SURAT_CUSTOM("Kustomisasi Surat", "surat_custom");
}