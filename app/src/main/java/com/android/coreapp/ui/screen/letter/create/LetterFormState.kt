package com.android.coreapp.ui.screen.letter.create

import com.android.coreapp.ui.screen.letter.components.LetterType

data class LetterFormState(
    val letterType: LetterType? = null,
    val title: String = "",
    val description: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val attachmentDescription: String = "",
    val attachmentFile: ByteArray? = null,
    val attachmentFileName: String = "",
    val attachmentUrl: String? = null,
    val ccList: List<String> = emptyList(),
    val isPrinted: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as LetterFormState

        if (letterType != other.letterType) return false
        if (title != other.title) return false
        if (description != other.description) return false
        if (startDate != other.startDate) return false
        if (endDate != other.endDate) return false
        if (startTime != other.startTime) return false
        if (endTime != other.endTime) return false
        if (attachmentDescription != other.attachmentDescription) return false
        if (attachmentFile != null) {
            if (other.attachmentFile == null) return false
            if (!attachmentFile.contentEquals(other.attachmentFile)) return false
        } else if (other.attachmentFile != null) return false
        if (attachmentFileName != other.attachmentFileName) return false
        if (attachmentUrl != other.attachmentUrl) return false
        if (ccList != other.ccList) return false
        if (isPrinted != other.isPrinted) return false

        return true
    }

    override fun hashCode(): Int {
        var result = letterType?.hashCode() ?: 0
        result = 31 * result + title.hashCode()
        result = 31 * result + description.hashCode()
        result = 31 * result + startDate.hashCode()
        result = 31 * result + endDate.hashCode()
        result = 31 * result + startTime.hashCode()
        result = 31 * result + endTime.hashCode()
        result = 31 * result + attachmentDescription.hashCode()
        result = 31 * result + (attachmentFile?.contentHashCode() ?: 0)
        result = 31 * result + attachmentFileName.hashCode()
        result = 31 * result + (attachmentUrl?.hashCode() ?: 0)
        result = 31 * result + ccList.hashCode()
        result = 31 * result + isPrinted.hashCode()
        return result
    }
}