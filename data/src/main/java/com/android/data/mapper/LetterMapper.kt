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
        val meta = mutableMapOf<String, Any?>()
        createLetter.beginDate?.let { meta["beginDate"] = it }
        createLetter.endDate?.let { meta["endDate"] = it }
        createLetter.isPrinted?.let { meta["isPrinted"] = it }

        return LetterRequest(
            reason = createLetter.reason,
            recipientIds = createLetter.recipientIds,
            attachment = createLetter.attachment,
            subject = createLetter.subject,
            letterType = createLetter.letterType,
            meta = if (meta.isEmpty()) null else meta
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
        return response.result?.toLetterDetail()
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
            beginDate = meta?.get("beginDate") as? String,
            endDate = meta?.get("endDate") as? String,
            recipientIds = recipients?.mapNotNull { it?.id },
            attachment = attachment,
            isPrinted = meta?.get("isPrinted") as? Boolean,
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
            beginDate = meta?.get("beginDate") as? String,
            endDate = meta?.get("endDate") as? String,
            letterDate = letterDate,
            letterNumber = letterNumber,
            letterResult = letterResult,
            attachment = attachment,
            isPrinted = meta?.get("isPrinted") as? Boolean,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
            applicant = applicant?.toUserInfo(),
            reviewer = reviewer?.toUserInfo(),
            recipients = recipients?.mapNotNull { it?.toUserInfo() },
            history = history?.mapNotNull { it?.toHistory() }
        )
    }

    private fun com.android.data.source.remote.dto.response.ResultDetail.toLetterDetail(): LetterDetail {
        return LetterDetail(
            id = id,
            subject = subject,
            reason = reason,
            letterType = letterType,
            beginDate = meta?.get("beginDate") as? String,
            endDate = meta?.get("endDate") as? String,
            letterDate = letterDate,
            letterNumber = letterNumber,
            letterResult = letterResult,
            attachment = attachment,
            isPrinted = meta?.get("isPrinted") as? Boolean,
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

    private fun com.android.data.source.remote.dto.response.RecipientsDetailItem.toUserInfo(): UserInfo {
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

    private fun com.android.data.source.remote.dto.response.ActorDetail.toUserInfo(): UserInfo {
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

    private fun com.android.data.source.remote.dto.response.HistoryDetailItem.toHistory(): History {
        return History(
            actor = actor?.toUserInfo(),
            note = note,
            attachment = attachment?.toString(),
            status = status,
            timestamp = timestamp
        )
    }
}
