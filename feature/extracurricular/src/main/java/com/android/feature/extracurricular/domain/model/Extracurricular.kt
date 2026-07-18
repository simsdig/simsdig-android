package com.android.feature.extracurricular.domain.model

/** Ekstrakurikuler sebagai kartu di daftar (proyeksi publik). */
data class Extracurricular(
    val id: String,
    val slug: String,
    val title: String,
    val shortDescription: String,
    val imageUrl: String?,
)
