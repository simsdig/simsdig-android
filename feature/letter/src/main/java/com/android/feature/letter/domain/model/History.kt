package com.android.feature.letter.domain.model

import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.HistoryKind
import com.android.feature.letter.domain.model.request.RevisionItem

data class History(
    val actor: UserInfo? = null,
    val note: String? = null,
    val attachment: String? = null,
    val attachments: List<LetterAttachment>? = null,
    val status: String? = null,
    val timestamp: String? = null,
    val kind: HistoryKind? = null,
    /** On a REVISION entry, the note per item TU found wanting. */
    val items: List<RevisionItem> = emptyList(),
    val appointment: Appointment? = null,
)
