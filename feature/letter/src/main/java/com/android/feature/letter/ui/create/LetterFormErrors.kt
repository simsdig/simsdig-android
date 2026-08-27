package com.android.feature.letter.ui.create

import com.android.core.common.FieldError

/**
 * Core's own copy for `E-350016`, so the refusal the form makes before the request reads exactly
 * like the one that comes back when only the server makes it.
 */
const val SECOND_NAME_REQUIRED = "Minimal harus ada 1 orang selain pemohon"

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

/**
 * Writes the server's own messages onto the fields they name.
 *
 * The names are Core's request keys, not this form's property names, so the two are mapped
 * explicitly — an unmapped one, or a `_root` error belonging to no input, is left to the toast
 * rather than dropped onto the nearest field. `recipientIds` is the one that matters here: a
 * letter refused with `E-350016` belongs under "Nama dalam Surat", not floating above the form.
 * Shared by create and revise so the two cannot disagree about where a refusal lands.
 */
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
