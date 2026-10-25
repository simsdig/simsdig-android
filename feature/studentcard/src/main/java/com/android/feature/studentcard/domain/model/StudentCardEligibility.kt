package com.android.feature.studentcard.domain.model

data class StudentCardEligibility(
    val status: StudentCardStatus,

    val eligible: Boolean,

    val blockers: List<CardBlocker> = emptyList(),
) {

    val statusLabel: String? get() = status.label

    val canDownload: Boolean get() = eligible
}
