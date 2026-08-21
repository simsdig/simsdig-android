package com.android.feature.studentcard.data.mapper

import com.android.feature.studentcard.data.remote.dto.MissingFieldDto
import com.android.feature.studentcard.data.remote.dto.StudentCardEligibilityDto
import com.android.feature.studentcard.domain.model.CardBlocker
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardStatus

/**
 * All of the wire's nullability is absorbed here, and none of it is allowed to become an error.
 *
 * The rule for this screen is that it always draws something: a card, or a list of reasons. So a
 * response the mapper only half understands still produces a usable [StudentCardEligibility] —
 * worst case one whose verdict is "try the PDF and let the server answer".
 */
internal fun StudentCardEligibilityDto?.toDomain(): StudentCardEligibility {
    val status = StudentCardStatus.from(this?.status)
    val blockers = this?.missingFields.orEmpty().mapNotNull { it.toDomain() }

    return StudentCardEligibility(
        status = status,
        eligible = this?.eligible ?: status.impliesEligible(hasBlockers = blockers.isNotEmpty()),
        blockers = blockers,
    )
}

/**
 * A row with no label says nothing a reader can act on, so it is dropped rather than rendered as an
 * empty line. Everything the server does label is kept verbatim.
 *
 * Every row here comes from the completeness check, which is the student's own record — so all of
 * them lead to the profile form. The administrator-owned refusals (letterhead, signing position)
 * never arrive through this list; they come back as a refusal on the request itself.
 */
private fun MissingFieldDto.toDomain(): CardBlocker? {
    val label = label?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return CardBlocker(label = label, fixable = true)
}

/**
 * The fallback verdict when the server sent no `eligible` flag.
 *
 * Anything with a blocker is locked. Otherwise the benefit of the doubt: an unrecognised status
 * with nothing listed against it means this build is behind Core, not that the student has no
 * card — and the PDF request is the gate that actually decides.
 */
private fun StudentCardStatus.impliesEligible(hasBlockers: Boolean): Boolean = when {
    hasBlockers -> false
    this == StudentCardStatus.INCOMPLETE -> false
    else -> true
}
