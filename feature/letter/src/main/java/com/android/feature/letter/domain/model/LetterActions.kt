package com.android.feature.letter.domain.model

import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestFieldValue

data class LetterActions(
    val beginDate: String,
    val reason: String,
    val recipientIds: List<String>,
    val attachments: List<LetterAttachment>,
    val endDate: String,
    val subject: String,
    val isPrinted: Boolean,
    val letterType: String,
    val actions: String,
    /** Replaces the stored answers whole; null keeps them. */
    val fieldValues: Map<String, RequestFieldValue>? = null,
    /** New set hours; null leaves the stored ones unless [clearHours] is set. */
    val hours: Hours? = null,
    /** The letter had set hours and the form no longer asks for them: the API's "whole days again". */
    val clearHours: Boolean = false,
)
