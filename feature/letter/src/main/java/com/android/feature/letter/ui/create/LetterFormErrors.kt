package com.android.feature.letter.ui.create

import com.android.core.common.FieldError

data class LetterFormErrors(
    val letterType: String? = null,
    val title: String? = null,
    val description: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val attachment: String? = null,
    val cc: String? = null
)

// Keys are Core's request keys, mapped explicitly; unmapped or `_root` errors are left to the toast.
internal fun LetterFormErrors.withServerErrors(fieldErrors: List<FieldError>): LetterFormErrors {
    if (fieldErrors.isEmpty()) return this
    val byField = fieldErrors.associate { it.field to it.message }
    return copy(
        letterType = byField["letterType"] ?: letterType,
        title = byField["subject"] ?: title,
        description = byField["reason"] ?: description,
        startDate = byField["beginDate"] ?: startDate,
        endDate = byField["endDate"] ?: endDate,
        attachment = byField["attachments"] ?: attachment,
        cc = byField["recipientIds"] ?: cc
    )
}
