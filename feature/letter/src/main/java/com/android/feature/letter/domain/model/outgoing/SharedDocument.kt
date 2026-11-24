package com.android.feature.letter.domain.model.outgoing

import com.android.feature.letter.domain.model.request.LetterValidity

/** A signed outgoing letter shared with the reader (`view=SHARED`). */
data class SharedDocument(
    val id: String,
    val subject: String,
    val number: String?,
    val letterDate: String?,
    val typeName: String,
    val signedFileKey: String?,
    val validity: LetterValidity?,
    val completedAt: String?,
)
