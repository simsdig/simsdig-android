package com.android.feature.extracurricular.domain.model

data class ExtracurricularMembership(
    val extracurricularId: String,
    val status: MemberStatus,
    val rejectionNote: String?,
)
