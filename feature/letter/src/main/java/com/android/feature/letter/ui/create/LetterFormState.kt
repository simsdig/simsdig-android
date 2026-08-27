package com.android.feature.letter.ui.create

import com.android.feature.letter.domain.model.LetterType

const val MAX_LETTER_ATTACHMENTS = 3

data class LetterAttachmentForm(
    val fileName: String,
    val key: String,
    val type: String
)

/**
 * The applicant as the form carries them: the first name in "Nama dalam Surat", locked.
 *
 * Held beside [LetterFormState] rather than inside it because it is not something the applicant can
 * edit — it is read off the session on create and off the letter on revise, it is kept out of the
 * people picker's options so it cannot be chosen a second time, and it is added back to
 * `recipientIds` on submit. [LetterFormState.ccList] stays "everyone else", so the count the form
 * validates ("minimal 1 orang selain pemohon") is a count of that list alone.
 */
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
    val ccList: List<String> = emptyList(),
    val isPrinted: Boolean = false
)
