package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.Actor
import com.android.feature.letter.data.remote.dto.ActorDetail
import com.android.feature.letter.data.remote.dto.Applicant
import com.android.feature.letter.data.remote.dto.HistoryDetailItem
import com.android.feature.letter.data.remote.dto.HistoryItem
import com.android.feature.letter.data.remote.dto.LetterActionRequest
import com.android.feature.letter.data.remote.dto.LetterAttachmentDto
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LetterRequest
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.ListRecipientsResponse
import com.android.feature.letter.data.remote.dto.RecipientsDetailItem
import com.android.feature.letter.data.remote.dto.RecipientsItem
import com.android.feature.letter.data.remote.dto.ResultDetail
import com.android.feature.letter.data.remote.dto.ResultLetter
import com.android.feature.letter.data.remote.dto.ResultListRecipients
import com.android.feature.letter.data.remote.dto.Reviewer
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.model.UserInfo

object LetterMapper {

    // Domain to DTO (Request)
    fun toRequest(createLetter: CreateLetter): LetterRequest {
        return LetterRequest(
            reason = createLetter.reason,
            recipientIds = createLetter.recipientIds,
            attachments = createLetter.attachments.map { it.toDto() },
            subject = createLetter.subject,
            letterType = createLetter.letterType,
            beginDate = createLetter.beginDate,
            endDate = createLetter.endDate,
            isPrinted = createLetter.isPrinted,
        )
    }

    fun toRequest(resubmitLetter: LetterActions): LetterActionRequest {
        return LetterActionRequest(
            beginDate = resubmitLetter.beginDate,
            reason = resubmitLetter.reason,
            recipientIds = resubmitLetter.recipientIds,
            // RESUBMIT's attachments field is optional with minItems 1 when present — an empty
            // list is sent as null so Gson omits the key entirely, leaving attachments untouched.
            attachments = resubmitLetter.attachments.takeIf { it.isNotEmpty() }?.map { it.toDto() },
            endDate = resubmitLetter.endDate,
            subject = resubmitLetter.subject,
            action = resubmitLetter.actions
        )
    }

    // DTO to Domain (Response)
    fun toDomain(response: LetterResponse): Letter? {
        return response.result?.toLetter()
    }

    fun toDomainList(response: LettersResponse): List<Letter> {
        return response.result?.map { it.toLetter() } ?: emptyList()
    }

    fun toLetterDetail(response: LetterResponse): LetterDetail? {
        return response.result?.toLetterDetail()
    }

    fun toDomain(response: LetterDetailResponse): LetterDetail? {
        return response.result?.toLetterDetail()
    }

    fun toDomainListRecipients(response: ListRecipientsResponse): List<ListRecipients> {
        return response.result?.mapNotNull { it?.toListRecipients() } ?: emptyList()
    }

    private fun ResultListRecipients.toListRecipients(): ListRecipients {
        return ListRecipients(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun ResultLetter.toLetter(): Letter {
        return Letter(
            id = id,
            subject = subject,
            reason = reason,
            letterType = letterType,
            beginDate = beginDate,
            endDate = endDate,
            recipientIds = recipients?.mapNotNull { it?.id },
            attachments = attachments?.mapNotNull { it?.toDomain() },
            isPrinted = isPrinted,
            createdAt = createdAt,
            updatedAt = updatedAt,
            status = status,
            reviewer = reviewer?.name
        )
    }

    private fun ResultLetter.toLetterDetail(): LetterDetail {
        return LetterDetail(
            id = id,
            subject = subject,
            reason = reason,
            letterType = letterType,
            beginDate = beginDate,
            endDate = endDate,
            letterDate = letterDate,
            letterNumber = letterNumber,
            letterResult = letterResult,
            attachments = attachments?.mapNotNull { it?.toDomain() },
            isPrinted = isPrinted,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
            applicant = applicant?.toUserInfo(),
            reviewer = reviewer?.toUserInfo(),
            recipients = recipients?.mapNotNull { it?.toUserInfo() },
            history = history?.mapNotNull { it?.toHistory() }
        )
    }

    private fun ResultDetail.toLetterDetail(): LetterDetail {
        return LetterDetail(
            id = id,
            subject = subject,
            reason = reason,
            letterType = letterType,
            beginDate = beginDate,
            endDate = endDate,
            letterDate = letterDate,
            letterNumber = letterNumber,
            letterResult = letterResult,
            attachments = attachments?.mapNotNull { it?.toDomain() },
            isPrinted = isPrinted,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
            applicant = applicant?.toUserInfo(),
            reviewer = reviewer?.toUserInfo(),
            recipients = recipients?.mapNotNull { it?.toUserInfo() },
            history = history?.mapNotNull { it?.toHistory() }
        )
    }

    private fun Applicant.toUserInfo(): UserInfo {
        return UserInfo(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun Reviewer.toUserInfo(): UserInfo {
        return UserInfo(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun RecipientsItem.toUserInfo(): UserInfo {
        return UserInfo(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun RecipientsDetailItem.toUserInfo(): UserInfo {
        return UserInfo(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun Actor.toUserInfo(): UserInfo {
        return UserInfo(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun ActorDetail.toUserInfo(): UserInfo {
        return UserInfo(
            id = id,
            name = name,
            email = email,
            image = image
        )
    }

    private fun HistoryItem.toHistory(): History {
        return History(
            actor = actor?.toUserInfo(),
            note = note,
            attachment = attachment,
            attachments = attachments?.mapNotNull { it?.toDomain() },
            status = status,
            timestamp = timestamp
        )
    }

    private fun HistoryDetailItem.toHistory(): History {
        return History(
            actor = actor?.toUserInfo(),
            note = note,
            attachment = attachment,
            attachments = attachments?.mapNotNull { it?.toDomain() },
            status = status,
            timestamp = timestamp
        )
    }

    private fun LetterAttachmentDto.toDomain(): LetterAttachment? {
        if (type == null || key == null) return null
        return LetterAttachment(type = type, key = key)
    }

    private fun LetterAttachment.toDto(): LetterAttachmentDto {
        return LetterAttachmentDto(type = type, key = key)
    }
}
