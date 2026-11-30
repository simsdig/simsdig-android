package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.outgoing.OutgoingCanDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingDecisionRequest
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingEventDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingLetterDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingReviewRequest
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingRolesDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingVersionDto
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingCan
import com.android.feature.letter.domain.model.outgoing.OutgoingEvent
import com.android.feature.letter.domain.model.outgoing.OutgoingEventKind
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.model.outgoing.OutgoingSource
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.model.outgoing.VersionReason

object OutgoingLetterMapper {

    private const val FORWARD = "FORWARD"
    private const val RETURN = "RETURN"
    private const val APPROVE = "APPROVE"
    private const val REJECT = "REJECT"

    // ---- responses ----

    fun toRoles(dto: OutgoingRolesDto?): OutgoingRoles = OutgoingRoles(
        tu = dto?.tu ?: false,
        principal = dto?.principal ?: false,
        coordinator = dto?.coordinator ?: false,
        watch = dto?.watch ?: false,
        drafter = dto?.drafter ?: false,
    )

    fun toListItem(dto: OutgoingLetterDto): OutgoingLetterListItem = OutgoingLetterListItem(
        id = dto.id.orEmpty(),
        source = OutgoingSource.from(dto.source),
        status = OutgoingLetterStatus.from(dto.status),
        subject = dto.subject.orEmpty(),
        recipient = dto.recipient.orEmpty(),
        number = dto.number?.takeIf { it.isNotBlank() },
        letterDate = dto.letterDate?.takeIf { it.isNotBlank() },
        letterTypeId = dto.letterType?.id.orEmpty(),
        letterTypeName = dto.letterType?.name.orEmpty(),
        createdBy = DispositionMapper.toPerson(dto.createdBy),
        approvedBy = DispositionMapper.toPerson(dto.approvedBy),
        signedFile = DispositionMapper.toFile(dto.signedFile),
        dispositionId = dto.dispositionId?.takeIf { it.isNotBlank() },
        letterId = dto.letterId?.takeIf { it.isNotBlank() },
        completedAt = dto.completedAt?.takeIf { it.isNotBlank() },
        createdAt = dto.createdAt.orEmpty(),
        updatedAt = dto.updatedAt.orEmpty(),
        validity = LetterValidity.from(dto.validity),
    )

    /** A shared row without an id cannot open its detail, so it is dropped like a task row. */
    fun toSharedDocument(dto: OutgoingLetterDto): SharedDocument? {
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        return SharedDocument(
            id = id,
            subject = dto.subject.orEmpty(),
            number = dto.number?.takeIf { it.isNotBlank() },
            letterDate = dto.letterDate?.takeIf { it.isNotBlank() },
            typeName = dto.letterType?.name.orEmpty(),
            signedFileKey = DispositionMapper.toFile(dto.signedFile)?.key,
            validity = LetterValidity.from(dto.validity),
            completedAt = dto.completedAt?.takeIf { it.isNotBlank() },
        )
    }

    /** A list row without an id cannot open its detail, so it is dropped rather than shown dead. */
    fun toNavigableListItem(dto: OutgoingLetterDto): OutgoingLetterListItem? =
        toListItem(dto).takeIf { it.id.isNotBlank() }

    fun toVersion(dto: OutgoingVersionDto): OutgoingVersion = OutgoingVersion(
        id = dto.id.orEmpty(),
        number = dto.number ?: 0,
        reason = VersionReason.from(dto.reason),
        body = dto.body.orEmpty(),
        file = DispositionMapper.toFile(dto.file),
        note = dto.note?.takeIf { it.isNotBlank() },
        author = DispositionMapper.toPerson(dto.author),
        createdAt = dto.createdAt.orEmpty(),
    )

    fun toEvent(dto: OutgoingEventDto): OutgoingEvent = OutgoingEvent(
        id = dto.id.orEmpty(),
        kind = OutgoingEventKind.from(dto.kind),
        actor = DispositionMapper.toPerson(dto.actor),
        note = dto.note?.takeIf { it.isNotBlank() },
        versionNumber = dto.versionNumber,
        createdAt = dto.createdAt.orEmpty(),
    )

    fun toCan(dto: OutgoingCanDto?): OutgoingCan = OutgoingCan(
        edit = dto?.edit ?: false,
        submit = dto?.submit ?: false,
        review = dto?.review ?: false,
        decide = dto?.decide ?: false,
        number = dto?.number ?: false,
        changeSignature = dto?.changeSignature ?: false,
        complete = dto?.complete ?: false,
        share = dto?.share ?: false,
        cancel = dto?.cancel ?: false,
        invalidate = dto?.invalidate ?: false,
    )

    fun toDetail(dto: OutgoingLetterDto): OutgoingLetterDetail = OutgoingLetterDetail(
        item = toListItem(dto),
        body = dto.body.orEmpty(),
        draftFile = DispositionMapper.toFile(dto.draftFile),
        // Oldest first, which is the order the history is read in; ISO timestamps sort as text.
        versions = dto.versions.orEmpty().filterNotNull().map(::toVersion).sortedBy { it.number },
        events = dto.events.orEmpty().filterNotNull().map(::toEvent).sortedBy { it.createdAt },
        can = toCan(dto.can),
    )

    // ---- requests ----

    fun toReviewRequest(action: ReviewAction): OutgoingReviewRequest = when (action) {
        is ReviewAction.Forward -> OutgoingReviewRequest(FORWARD, optionalNote(action.note))
        is ReviewAction.Return -> OutgoingReviewRequest(RETURN, action.note.trim())
    }

    fun toDecisionRequest(action: DecisionAction): OutgoingDecisionRequest = when (action) {
        is DecisionAction.Approve -> OutgoingDecisionRequest(APPROVE, optionalNote(action.note))
        is DecisionAction.Return -> OutgoingDecisionRequest(RETURN, action.note.trim())
        is DecisionAction.Reject -> OutgoingDecisionRequest(REJECT, action.note.trim())
    }

    private fun optionalNote(note: String?): String? = note?.trim()?.takeIf { it.isNotEmpty() }
}
