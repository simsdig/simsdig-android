package com.android.data.mapper

import com.android.data.source.remote.dto.request.LetterActionRequest
import com.android.data.source.remote.dto.request.LetterRequest
import com.android.data.source.remote.dto.request.PresignedRequest
import com.android.data.source.remote.dto.response.Actor
import com.android.data.source.remote.dto.response.Applicant
import com.android.data.source.remote.dto.response.HistoryItem
import com.android.data.source.remote.dto.response.LetterDetailResponse
import com.android.data.source.remote.dto.response.LetterResponse
import com.android.data.source.remote.dto.response.LettersResponse
import com.android.data.source.remote.dto.response.ListRecipientsResponse
import com.android.data.source.remote.dto.response.PresignedResponse
import com.android.data.source.remote.dto.response.RecipientsItem
import com.android.data.source.remote.dto.response.ResultLetter
import com.android.data.source.remote.dto.response.ResultListRecipients
import com.android.data.source.remote.dto.response.Reviewer
import com.android.domain.model.letter.CreateLetter
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.model.letter.History
import com.android.domain.model.letter.Letter
import com.android.domain.model.letter.LetterActions
import com.android.domain.model.letter.LetterDetail
import com.android.domain.model.letter.ListRecipients
import com.android.domain.model.letter.Presigned
import com.android.domain.model.letter.UserInfo

object LetterMapper {

    // Domain to DTO (Request)
    fun toRequest(createLetter: CreateLetter): LetterRequest {
        return LetterRequest(
            beginDate = createLetter.beginDate,
            reason = createLetter.reason,
            recipientIds = createLetter.recipientIds,
            attachment = createLetter.attachment,
            endDate = createLetter.endDate,
            subject = createLetter.subject,
            isPrinted = createLetter.isPrinted,
            letterType = createLetter.letterType
        )
    }

    fun toRequest(createPresigned: CreatePresigned): PresignedRequest {
        return PresignedRequest(
            fileName = createPresigned.fileName,
            fileSize = createPresigned.fileSize,
            type = createPresigned.type,
            fileType = createPresigned.fileType,
            acl = createPresigned.acl
        )
    }

    fun toRequest(resubmitLetter: LetterActions): LetterActionRequest {
        return LetterActionRequest(
            beginDate = resubmitLetter.beginDate,
            reason = resubmitLetter.reason,
            recipientIds = resubmitLetter.recipientIds,
            attachment = resubmitLetter.attachment,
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
        return response.result?.let { result ->
            LetterDetail(
                id = result.id,
                subject = result.subject,
                reason = result.reason,
                letterType = result.letterType,
                beginDate = result.beginDate,
                endDate = result.endDate,
                letterDate = result.letterDate,
                letterNumber = result.letterNumber,
                letterResult = result.letterResult,
                attachment = result.attachment,
                isPrinted = result.isPrinted,
                status = result.status,
                createdAt = result.createdAt,
                updatedAt = result.updatedAt,
                applicant = result.applicant?.let {
                     UserInfo(
                         id = it.id,
                         name = it.name,
                         email = it.email,
                         image = it.image
                     )
                },
                reviewer = result.reviewer?.let {
                    UserInfo(
                        id = it.id,
                        name = it.name,
                        email = it.email,
                        image = it.image
                    )
                },
                recipients = result.recipients?.mapNotNull { item ->
                    item?.let {
                        UserInfo(
                            id = it.id,
                            name = it.name,
                            email = it.email,
                            image = it.image
                        )
                    }
                },
                history = result.history?.mapNotNull { item ->
                    item?.let {
                        History(
                            actor = it.actor?.let { actor ->
                                UserInfo(
                                    id = actor.id,
                                    name = actor.name,
                                    email = actor.email,
                                    image = actor.image
                                )
                            },
                            note = it.note,
                            attachment = it.attachment?.toString(),
                            status = it.status,
                            timestamp = it.timestamp
                        )
                    }
                }
            )
        }
    }

    fun toDomainListRecipients(response: ListRecipientsResponse): List<ListRecipients> {
        return response.result?.mapNotNull { it?.toListRecipients() } ?: emptyList()
    }

    fun toDomain(responsePresigned: PresignedResponse): Presigned {
        return Presigned(
            success = responsePresigned.success,
            uploadUrl = responsePresigned.result?.uploadUrl,
            fileUrl = responsePresigned.result?.fileUrl,
            message = responsePresigned.message,
            errors = responsePresigned.errors
        )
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
            attachment = attachment,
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
            attachment = attachment,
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

    private fun Actor.toUserInfo(): UserInfo {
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
            status = status,
            timestamp = timestamp
        )
    }
}