package com.android.feature.extracurricular.domain.model

data class Extracurricular(
    val id: String,
    val slug: String,
    val title: String,
    val shortDescription: String,
    val imageUrl: String?,
    val advisorName: String? = null,
    val advisorPhotoUrl: String? = null,
    val schedules: List<ExtracurricularSchedule> = emptyList(),
    val isDraft: Boolean = false,
)
