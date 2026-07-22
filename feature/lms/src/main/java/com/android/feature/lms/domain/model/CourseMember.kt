package com.android.feature.lms.domain.model

/** A student enrolled in a teacher's course, as shown in the Anggota tab. */
data class CourseMember(
    val id: String,
    val name: String,
    val nisn: String = "",
    val nipd: String = "",
    val imageUrl: String = "",
    val rombel: String = "", // student's home class, e.g. "10-2"; may differ from the course's own class
)
