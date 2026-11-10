package com.android.feature.letter.ui.create

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.components.DropdownOption

const val MAX_LETTER_ATTACHMENTS = 3

data class LetterAttachmentForm(
    val fileName: String,
    val key: String,
    val type: String
)

// Locked first name; kept out of ccList and picker options, added back to recipientIds on submit.
data class LetterApplicant(
    val id: String,
    val name: String
)

data class LetterFormState(
    val letterType: LetterType? = null,
    val title: String = "",
    val description: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val attachments: List<LetterAttachmentForm> = emptyList(),
    // Labels travel with the ids: the picker's options are only the latest search result (SG-457).
    val ccList: List<DropdownOption<String>> = emptyList(),
    val isPrinted: Boolean = false
)
