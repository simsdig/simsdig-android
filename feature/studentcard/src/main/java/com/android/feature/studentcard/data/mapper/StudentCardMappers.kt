package com.android.feature.studentcard.data.mapper

import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityDto
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardStatus

internal fun StudentCardEligibilityDto?.toDomain(): StudentCardEligibility {
    val status = StudentCardStatus.from(this?.status)
    val missingCount = this?.missingCount ?: 0
    val photoMissing = this?.photoMissing == true

    return StudentCardEligibility(
        status = status,
        eligible = this?.eligible ?: status.impliesEligible(isMissingData = missingCount > 0 || photoMissing),
        missingFieldCount = (if (photoMissing) missingCount - 1 else missingCount).coerceAtLeast(0),
        photoMissing = photoMissing,
    )
}

private fun StudentCardStatus.impliesEligible(isMissingData: Boolean): Boolean = when {
    isMissingData -> false
    this == StudentCardStatus.INCOMPLETE -> false
    else -> true
}
