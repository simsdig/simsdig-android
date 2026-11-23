package com.android.feature.letter.data.mapper

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.feature.letter.data.remote.dto.Actor
import com.android.feature.letter.data.remote.dto.ActorDetail
import com.android.feature.letter.data.remote.dto.Applicant
import com.android.feature.letter.data.remote.dto.ApplicantProfileDto
import com.android.feature.letter.data.remote.dto.HistoryDetailItem
import com.android.feature.letter.data.remote.dto.HistoryItem
import com.android.feature.letter.data.remote.dto.LetterActionRequest
import com.android.feature.letter.data.remote.dto.LetterAttachmentDto
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LetterFieldDefinitionDto
import com.android.feature.letter.data.remote.dto.LetterRequest
import com.android.feature.letter.data.remote.dto.LetterRequestCanDto
import com.android.feature.letter.data.remote.dto.LetterRequestDecisionRequest
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LetterTypesResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.ListRecipientsResponse
import com.android.feature.letter.data.remote.dto.RecipientsDetailItem
import com.android.feature.letter.data.remote.dto.RecipientsItem
import com.android.feature.letter.data.remote.dto.ResultDetail
import com.android.feature.letter.data.remote.dto.ResultLetter
import com.android.feature.letter.data.remote.dto.ResultListRecipients
import com.android.feature.letter.data.remote.dto.Reviewer
import com.android.feature.letter.domain.model.ApplicantProfile
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterRequestCan
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.model.UserInfo
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.domain.model.request.Fulfillment
import com.android.feature.letter.domain.model.request.HistoryKind
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.model.request.RequestType
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

object LetterMapper {

    private const val APPROVE_REQUEST = "APPROVE_REQUEST"
    private const val REJECT_REQUEST = "REJECT_REQUEST"
    private const val YES = "Ya"
    private const val NO = "Tidak"

    fun toRequest(createLetter: CreateLetter): LetterRequest {
        return LetterRequest(
            reason = createLetter.reason,
            // A type that names nobody sends no key at all rather than an empty list.
            recipientIds = createLetter.recipientIds.takeIf { it.isNotEmpty() },
            attachments = createLetter.attachments.map { it.toDto() },
            subject = createLetter.subject,
            // Blank is the old "no kind chosen" sentinel; the type-driven form names `letterTypeId` instead.
            letterType = createLetter.letterType?.takeIf { it.isNotBlank() },
            // A request of an undated type has no range; blank must not reach the server as a malformed date.
            beginDate = createLetter.beginDate.takeIf { it.isNotBlank() },
            endDate = createLetter.endDate.takeIf { it.isNotBlank() },
            isPrinted = createLetter.isPrinted,
            letterTypeId = createLetter.letterTypeId?.takeIf { it.isNotBlank() },
            fieldValues = createLetter.fieldValues.takeIf { it.isNotEmpty() }?.let(RequestTypeMapper::toJson),
            hours = RequestTypeMapper.toDto(createLetter.hours),
        )
    }

    fun toRequest(resubmitLetter: LetterActions): LetterActionRequest {
        return LetterActionRequest(
            beginDate = resubmitLetter.beginDate.takeIf { it.isNotBlank() },
            reason = resubmitLetter.reason,
            // RESUBMIT takes minItems 1 when present, so "names nobody" is an omitted key, never `[]`.
            recipientIds = resubmitLetter.recipientIds.takeIf { it.isNotEmpty() },
            // Empty list becomes null so Gson omits the key; RESUBMIT requires minItems 1 when present.
            attachments = resubmitLetter.attachments.takeIf { it.isNotEmpty() }?.map { it.toDto() },
            endDate = resubmitLetter.endDate.takeIf { it.isNotBlank() },
            subject = resubmitLetter.subject,
            action = resubmitLetter.actions,
            // A present map replaces the stored answers whole, even an empty one; null keeps them.
            fieldValues = resubmitLetter.fieldValues?.let(RequestTypeMapper::toJson),
            // Three cases on the wire: the object, an explicit null ("whole days again"), or no key (keep).
            hours = RequestTypeMapper.toDto(resubmitLetter.hours)?.let { Patchable.Value(it) }
                ?: if (resubmitLetter.clearHours) Patchable.Null else Patchable.Unset,
        )
    }

    fun toRequest(decision: RequestDecision): LetterRequestDecisionRequest = when (decision) {
        is RequestDecision.Approve -> LetterRequestDecisionRequest(
            action = APPROVE_REQUEST,
            note = decision.note?.trim()?.takeIf { it.isNotEmpty() }
        )
        is RequestDecision.Decline -> LetterRequestDecisionRequest(
            action = REJECT_REQUEST,
            note = decision.note.trim()
        )
    }

    fun toApprovalsPage(response: LettersResponse, requestedPage: Int): DispositionPage<Letter> {
        val items = toDomainList(response)
        val meta = response.meta
        val page = meta?.page ?: requestedPage
        val limit = meta?.limit
        val total = meta?.total ?: ((page - 1) * (limit ?: items.size) + items.size)
        val hasMore = meta?.total != null && limit != null && page * limit < total
        return DispositionPage(items = items, page = page, total = total, hasMore = hasMore)
    }

    fun toRequestTypes(response: LetterTypesResponse): List<RequestType> =
        RequestTypeMapper.toRequestTypes(response)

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
            reviewer = reviewer?.name,
            applicantName = applicant?.name,
            typeName = (letterTypeDefinition ?: type)?.name?.takeIf { it.isNotBlank() },
            approvalStatus = ApprovalStatus.from(approvalStatus),
            appointment = RequestTypeMapper.toAppointment(appointment),
            fulfillment = (fulfillment ?: (letterTypeDefinition ?: type)?.fulfillment)
                ?.takeIf { it.isNotBlank() }?.let(Fulfillment::from),
        )
    }

    private fun ResultLetter.toLetterDetail(): LetterDetail {
        val domainType = (type ?: letterTypeDefinition)?.let(RequestTypeMapper::toRequestType)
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
            history = history?.mapNotNull { it?.toHistory() },
            approvalStatus = ApprovalStatus.from(approvalStatus),
            appointment = RequestTypeMapper.toAppointment(appointment),
            validity = LetterValidity.from(validity),
            type = domainType,
            fieldValues = RequestTypeMapper.fromJson(domainType?.fields.orEmpty(), fieldValues),
            hours = RequestTypeMapper.toHours(startTime, endTime),
            rowFulfillment = fulfillment?.takeIf { it.isNotBlank() }?.let(Fulfillment::from),
        )
    }

    private fun ResultDetail.toLetterDetail(): LetterDetail {
        val domainType = type?.let(RequestTypeMapper::toRequestType)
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
            history = history?.mapNotNull { it?.toHistory() },
            can = can?.toCan(),
            approvalStatus = ApprovalStatus.from(approvalStatus),
            approver = approver?.toUserInfo(),
            typeName = type?.name?.takeIf { it.isNotBlank() },
            answers = toAnswers(type?.fields, fieldValues),
            applicantProfile = applicantProfile?.toDomain(),
            appointment = RequestTypeMapper.toAppointment(appointment),
            validity = LetterValidity.from(validity),
            type = domainType,
            fieldValues = RequestTypeMapper.fromJson(domainType?.fields.orEmpty(), fieldValues),
            hours = RequestTypeMapper.toHours(startTime, endTime),
            rowFulfillment = fulfillment?.takeIf { it.isNotBlank() }?.let(Fulfillment::from),
        )
    }

    private fun LetterRequestCanDto.toCan(): LetterRequestCan {
        return LetterRequestCan(approve = approve ?: false, decline = decline ?: false)
    }

    private fun ApplicantProfileDto.toDomain(): ApplicantProfile {
        return ApplicantProfile(
            nisn = nisn?.takeIf { it.isNotBlank() },
            className = className?.takeIf { it.isNotBlank() },
            studentStatus = studentStatus?.takeIf { it.isNotBlank() },
            graduationYear = graduationYear,
            violationPoints = violationPoints
        )
    }

    // Label -> answer, in the type's own field order; a field without an answer is left out.
    private fun toAnswers(
        fields: List<LetterFieldDefinitionDto?>?,
        values: JsonObject?
    ): List<Pair<String, String>> {
        if (fields == null || values == null) return emptyList()
        return fields.mapNotNull { field ->
            val key = field?.key?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val text = formatAnswer(values.get(key)) ?: return@mapNotNull null
            (field.label?.takeIf { it.isNotBlank() } ?: key) to text
        }
    }

    private val answerDay = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale("id", "ID"))
    private val isoDay = Regex("""^\d{4}-\d{2}-\d{2}""")

    /** A DATE or DATE_RANGE answer arrives as ISO; it keeps its first ten characters so it never slides a day with the zone. */
    private fun asAnswerDate(value: String): String =
        if (!isoDay.containsMatchIn(value)) value
        else runCatching { java.time.LocalDate.parse(value.take(10)).format(answerDay) }.getOrDefault(value)

    private fun formatAnswer(element: JsonElement?): String? = when {
        element == null || element is JsonNull -> null
        element is JsonPrimitive -> when {
            element.isBoolean -> if (element.asBoolean) YES else NO
            element.isNumber -> element.asBigDecimal.stripTrailingZeros().toPlainString()
            else -> element.asString.trim().let(::asAnswerDate)
        }
        element.isJsonArray -> element.asJsonArray
            .mapNotNull(::formatAnswer)
            .joinToString(", ")
        element.isJsonObject -> element.asJsonObject.entrySet()
            .mapNotNull { (_, value) -> formatAnswer(value) }
            .joinToString(" - ")
        else -> null
    }?.takeIf { it.isNotEmpty() }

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
            timestamp = timestamp,
            kind = HistoryKind.from(kind),
            items = RequestTypeMapper.toRevisionItems(items),
            appointment = RequestTypeMapper.toAppointment(appointment),
        )
    }

    private fun HistoryDetailItem.toHistory(): History {
        return History(
            actor = actor?.toUserInfo(),
            note = note,
            attachment = attachment,
            attachments = attachments?.mapNotNull { it?.toDomain() },
            status = status,
            timestamp = timestamp,
            kind = HistoryKind.from(kind),
            items = RequestTypeMapper.toRevisionItems(items),
            appointment = RequestTypeMapper.toAppointment(appointment),
        )
    }

    private fun LetterAttachmentDto.toDomain(): LetterAttachment? {
        if (type == null || key == null) return null
        return LetterAttachment(type = type, key = key, requirement = requirement?.takeIf { it.isNotBlank() })
    }

    private fun LetterAttachment.toDto(): LetterAttachmentDto {
        return LetterAttachmentDto(type = type, key = key, requirement = requirement)
    }
}
