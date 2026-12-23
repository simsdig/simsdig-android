package com.android.feature.studentcard.domain.model

data class StudentCardEligibility(
    val status: StudentCardStatus,

    val eligible: Boolean,

    /** Empty profile fields, without the photo. */
    val missingFieldCount: Int = 0,

    val photoMissing: Boolean = false,
) {

    val statusLabel: String? get() = status.label

    val canDownload: Boolean get() = eligible
}
