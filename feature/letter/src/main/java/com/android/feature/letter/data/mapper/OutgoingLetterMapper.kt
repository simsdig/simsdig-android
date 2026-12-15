package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.LetterFileDto
import com.android.feature.letter.data.remote.dto.PersonDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingCanDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingEventDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingLetterDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingRolesDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingVersionDto
import com.android.feature.letter.domain.model.LetterFile
import com.android.feature.letter.domain.model.LetterFileType
import com.android.feature.letter.domain.model.Person
import com.android.feature.letter.domain.model.outgoing.OutgoingCan
import com.android.feature.letter.domain.model.outgoing.OutgoingEvent
import com.android.feature.letter.domain.model.outgoing.OutgoingEventKind
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.model.outgoing.OutgoingSource
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.domain.model.outgoing.VersionReason

object OutgoingLetterMapper {

    fun toPerson(dto: PersonDto?): Person? {
        val id = dto?.id?.takeIf { it.isNotBlank() } ?: return null
        return Person(id = id, name = dto.name.orEmpty())
    }

    fun toFile(dto: LetterFileDto?): LetterFile? {
        val key = dto?.key?.takeIf { it.isNotBlank() } ?: return null
        return LetterFile(type = LetterFileType.from(dto.type), key = key)
    }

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
        createdBy = toPerson(dto.createdBy),
        approvedBy = toPerson(dto.approvedBy),
        signedFile = toFile(dto.signedFile),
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
            signedFileKey = toFile(dto.signedFile)?.key,
            validity = LetterValidity.from(dto.validity),
            completedAt = dto.completedAt?.takeIf { it.isNotBlank() },
        )
    }

    fun toVersion(dto: OutgoingVersionDto): OutgoingVersion = OutgoingVersion(
        id = dto.id.orEmpty(),
        number = dto.number ?: 0,
        reason = VersionReason.from(dto.reason),
        body = dto.body.orEmpty(),
        file = toFile(dto.file),
        note = dto.note?.takeIf { it.isNotBlank() },
        author = toPerson(dto.author),
        createdAt = dto.createdAt.orEmpty(),
    )

    fun toEvent(dto: OutgoingEventDto): OutgoingEvent = OutgoingEvent(
        id = dto.id.orEmpty(),
        kind = OutgoingEventKind.from(dto.kind),
        actor = toPerson(dto.actor),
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
        draftFile = toFile(dto.draftFile),
        // Oldest first, which is the order the history is read in; ISO timestamps sort as text.
        versions = dto.versions.orEmpty().filterNotNull().map(::toVersion).sortedBy { it.number },
        events = dto.events.orEmpty().filterNotNull().map(::toEvent).sortedBy { it.createdAt },
        can = toCan(dto.can),
    )
}
