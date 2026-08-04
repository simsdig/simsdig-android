package com.android.feature.extracurricular.domain.model

/**
 * Ekstrakurikuler sebagai kartu di daftar.
 *
 * [advisorName] dan [schedules] hanya terisi dari katalog siswa (`browse`); daftar pembina
 * (`api/extracurriculars`) tidak membawanya.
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
    /**
     * Klub yang belum diterbitkan. Cuma bisa true dari daftar pembina: katalog siswa sudah
     * disaring PUBLISHED, jadi ketiadaan status di sana bukan berarti draf.
     */
    val isDraft: Boolean = false,
)
