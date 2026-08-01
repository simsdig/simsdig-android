package com.android.feature.extracurricular.domain.model

/**
 * Ekstrakurikuler sebagai kartu di daftar.
 *
 * [advisorName] dan [schedules] hanya terisi dari katalog siswa (`browse`); daftar publik —
 * cadangan buat pembina yang tak punya `submit:extracurricular` — tidak membawanya.
 */
data class Extracurricular(
    val id: String,
    val slug: String,
    val title: String,
    val shortDescription: String,
    val imageUrl: String?,
    val advisorName: String? = null,
    val advisorPhotoUrl: String? = null,
    val schedules: List<ExtracurricularSchedule> = emptyList(),
)
