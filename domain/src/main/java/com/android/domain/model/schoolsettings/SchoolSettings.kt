package com.android.domain.model.schoolsettings

data class SchoolSettings(
    val schoolName: String,
    val appShortName: String,
    val logoUrl: String?,
    val activeAcademicYear: String?
)
