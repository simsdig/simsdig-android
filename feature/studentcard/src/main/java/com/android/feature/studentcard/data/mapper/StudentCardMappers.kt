package com.android.feature.studentcard.data.mapper

import com.android.feature.studentcard.data.remote.dto.MissingFieldDto
import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityDto
import com.android.feature.studentcard.domain.model.CardBlocker
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardStatus

internal fun StudentCardEligibilityDto?.toDomain(): StudentCardEligibility {
    val status = StudentCardStatus.from(this?.status)
    val blockers = this?.missingFields.orEmpty().mapNotNull { it.toDomain() }

    return StudentCardEligibility(
        status = status,
        eligible = this?.eligible ?: status.impliesEligible(hasBlockers = blockers.isNotEmpty()),
        blockers = blockers,
    )
}

private fun MissingFieldDto.toDomain(): CardBlocker? {
    val label = label?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return CardBlocker(label = label, fixable = true)
}

private fun StudentCardStatus.impliesEligible(hasBlockers: Boolean): Boolean = when {
    hasBlockers -> false
    this == StudentCardStatus.INCOMPLETE -> false
    else -> true
}
