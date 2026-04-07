package com.android.domain.model

data class SchoolSettings(
    val schoolName: String,
    val appShortName: String,
    val logoUrl: String?,
    val activeAcademicYear: String?
)
