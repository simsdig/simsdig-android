package com.android.feature.lms.domain.model

data class CourseMember(
    val id: String,
    val name: String,
    val nisn: String = "",
    val nipd: String = "",
    val imageUrl: String = "",
    val rombel: String = "", // may differ from the course's own class
)
