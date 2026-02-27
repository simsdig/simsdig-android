package com.android.coreapp.ui.screen.letter

import com.android.coreapp.ui.screen.letter.components.LetterItemData
import com.android.coreapp.ui.screen.letter.components.LetterStatus
import com.android.domain.model.letter.LetterType
import com.android.coreapp.utils.DateUtils
import com.android.domain.model.letter.Letter

object LetterUiMapper {

    fun toUiModel(letter: Letter): LetterItemData {
        val createdAtMillis = DateUtils.parseIsoToMillis(letter.createdAt)
        return LetterItemData(
            id = letter.id ?: "",
            title = letter.subject ?: "Tanpa Judul",
            description = letter.reason ?: "-",
            createdAt = createdAtMillis,
            formattedDate = DateUtils.formatDate(createdAtMillis),
            status = mapStatus(letter.status),
            letterType = mapType(letter.letterType),
            reviewerName = letter.reviewer
        )
    }

    private fun mapStatus(status: String?): LetterStatus {
        return when (status?.uppercase()) {
            "PENDING" -> LetterStatus.PENDING
            "PROCESS" -> LetterStatus.PROCESS
            "APPROVED" -> LetterStatus.APPROVED
            "REJECTED" -> LetterStatus.REJECTED
            "REVISION" -> LetterStatus.REVISION
            "CANCELLED" -> LetterStatus.CANCELLED
            else -> LetterStatus.PENDING
        }
    }

    private fun mapType(type: String?): LetterType = LetterType.fromApiKey(type)
}
