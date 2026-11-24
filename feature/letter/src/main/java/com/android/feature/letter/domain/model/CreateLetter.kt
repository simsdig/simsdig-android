package com.android.feature.letter.domain.model

import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestFieldValue

data class CreateLetter(
    val beginDate: String,
    val reason: String,
    val recipientIds: List<String>,
    val attachments: List<LetterAttachment>,
    val endDate: String,
    val subject: String,
    val isPrinted: Boolean,
    /** The older contract's kind; null (or blank) when the request is filed under [letterTypeId]. */
    val letterType: String? = null,
    /** The request type of the type-driven form (SG-491). */
    val letterTypeId: String? = null,
    val fieldValues: Map<String, RequestFieldValue> = emptyMap(),
    /** Set hours of a dispensation or surat tugas; null means whole days. */
    val hours: Hours? = null,
)
