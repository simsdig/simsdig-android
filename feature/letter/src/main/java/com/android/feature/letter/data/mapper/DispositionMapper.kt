package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.disposition.DispositionCanDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionCloseRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionCreateRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.disposition.DispositionEventDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionFileDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionForwardRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionRecipientDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionRolesDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionViewDto
import com.android.feature.letter.data.remote.dto.disposition.IncomingLetterDto
import com.android.feature.letter.data.remote.dto.disposition.PersonDto
import com.android.feature.letter.data.remote.dto.disposition.PositionOptionDto
import com.android.feature.letter.data.remote.dto.disposition.RecipientOptionsDto
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.DeadlineState
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionCan
import com.android.feature.letter.domain.model.disposition.DispositionEvent
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.disposition.DispositionStatus
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.model.disposition.EventKind
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.model.disposition.OutgoingLetterStatus
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.PositionOption
import com.android.feature.letter.domain.model.disposition.RecipientOptions
import com.android.feature.letter.domain.model.disposition.ReplyLetter

object DispositionMapper {

    private const val RECIPIENT_PERSON = "PERSON"
    private const val RECIPIENT_POSITION = "POSITION"
    private const val MODE_DIRECT = "DIRECT"

    // ---- responses ----

    fun toPerson(dto: PersonDto?): Person? {
        val id = dto?.id?.takeIf { it.isNotBlank() } ?: return null
        return Person(id = id, name = dto.name.orEmpty())
    }

    fun toFile(dto: DispositionFileDto?): DispositionFile? {
        val key = dto?.key?.takeIf { it.isNotBlank() } ?: return null
        return DispositionFile(type = DispositionFileType.from(dto.type), key = key)
    }

    fun toLetter(dto: IncomingLetterDto): IncomingLetter = IncomingLetter(
        id = dto.id.orEmpty(),
        number = dto.number?.takeIf { it.isNotBlank() },
        receivedDate = dto.receivedDate.orEmpty(),
        senderName = dto.senderName.orEmpty(),
        senderLetterNumber = dto.senderLetterNumber?.takeIf { it.isNotBlank() },
        senderLetterDate = dto.senderLetterDate.orEmpty(),
        subject = dto.subject.orEmpty(),
        nature = Nature.from(dto.nature),
        letterTypeId = dto.letterType?.id.orEmpty(),
        letterTypeName = dto.letterType?.name.orEmpty(),
        followUpEffect = dto.letterType?.followUpEffect?.takeIf { it.isNotBlank() },
        scans = dto.scans.orEmpty().mapNotNull(::toFile),
    )

    fun toEvent(dto: DispositionEventDto): DispositionEvent = DispositionEvent(
        id = dto.id.orEmpty(),
        kind = EventKind.from(dto.kind),
        actor = toPerson(dto.actor),
        recipient = toPerson(dto.recipient),
        previousHolder = toPerson(dto.previousHolder),
        recipientPositionName = dto.recipientPositionName?.takeIf { it.isNotBlank() },
        instruction = dto.instruction?.let(Instruction::from),
        note = dto.note?.takeIf { it.isNotBlank() },
        deadline = dto.deadline?.takeIf { it.isNotBlank() },
        result = dto.result?.let(DispositionResult::from),
        createdAt = dto.createdAt.orEmpty(),
    )

    fun toListItem(dto: DispositionDto): DispositionListItem = DispositionListItem(
        id = dto.id.orEmpty(),
        status = DispositionStatus.from(dto.status),
        result = dto.result?.let(DispositionResult::from),
        decision = dto.decision?.let(Decision::from),
        instruction = Instruction.from(dto.instruction),
        deadline = dto.deadline?.takeIf { it.isNotBlank() },
        deadlineState = DeadlineState.from(dto.deadlineState),
        holder = toPerson(dto.holder),
        draftByHolder = dto.draftByHolder ?: false,
        pointsSentAt = dto.pointsSentAt?.takeIf { it.isNotBlank() },
        closedAt = dto.closedAt?.takeIf { it.isNotBlank() },
        createdAt = dto.createdAt.orEmpty(),
        updatedAt = dto.updatedAt.orEmpty(),
        letter = dto.incomingLetter?.let(::toLetter) ?: emptyLetter(),
    )

    /** A list row without a letter id cannot open its detail, so it is dropped rather than shown dead. */
    fun toNavigableListItem(dto: DispositionDto): DispositionListItem? =
        toListItem(dto).takeIf { it.letter.id.isNotBlank() }

    fun toNavigableLetter(dto: IncomingLetterDto): IncomingLetter? =
        toLetter(dto).takeIf { it.id.isNotBlank() }

    fun toDisposition(dto: DispositionDto): Disposition = Disposition(
        item = toListItem(dto),
        note = dto.note?.takeIf { it.isNotBlank() },
        inputMode = dto.inputMode?.takeIf { it.isNotBlank() },
        disposedBy = toPerson(dto.disposedBy),
        createdBy = toPerson(dto.createdBy),
        sheetScans = dto.sheetScans.orEmpty().mapNotNull(::toFile),
        points = dto.points?.takeIf { it.isNotBlank() },
        assignees = dto.assignees.orEmpty().mapNotNull(::toPerson),
        resultNote = dto.resultNote?.takeIf { it.isNotBlank() },
        proofs = dto.proofs.orEmpty().mapNotNull(::toFile),
        // Oldest first, which is the order the history is read in; ISO timestamps sort as text.
        events = dto.events.orEmpty().filterNotNull().map(::toEvent).sortedBy { it.createdAt },
        replyLetter = dto.replyLetter?.id?.takeIf { it.isNotBlank() }?.let {
            ReplyLetter(id = it, status = OutgoingLetterStatus.from(dto.replyLetter.status))
        },
    )

    fun toCan(dto: DispositionCanDto?): DispositionCan = DispositionCan(
        dispose = dto?.dispose ?: false,
        record = dto?.record ?: false,
        forward = dto?.forward ?: false,
        close = dto?.close ?: false,
        replaceRecipient = dto?.replaceRecipient ?: false,
        changeDeadline = dto?.changeDeadline ?: false,
        comment = dto?.comment ?: false,
        recordMeeting = dto?.recordMeeting ?: false,
        draftReply = dto?.draftReply ?: false,
    )

    fun toView(dto: DispositionViewDto): DispositionView = DispositionView(
        disposition = dto.disposition?.let(::toDisposition),
        can = toCan(dto.can),
        defaultDeadlines = dto.defaultDeadlines
            ?.mapNotNull { (key, date) ->
                val nature = Nature.from(key).takeIf { it != Nature.UNKNOWN } ?: return@mapNotNull null
                val day = date?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                nature to day
            }
            ?.toMap()
            ?.takeIf { it.isNotEmpty() },
    )

    fun toRoles(dto: DispositionRolesDto?): DispositionRoles = DispositionRoles(
        tu = dto?.tu ?: false,
        reader = dto?.reader ?: false,
        principal = dto?.principal ?: false,
        coordinator = dto?.coordinator ?: false,
        watch = dto?.watch ?: false,
    )

    fun toPosition(dto: PositionOptionDto): PositionOption? {
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        return PositionOption(id = id, name = dto.name.orEmpty(), holder = toPerson(dto.holder))
    }

    fun toRecipientOptions(dto: RecipientOptionsDto?): RecipientOptions = RecipientOptions(
        positions = dto?.positions.orEmpty().filterNotNull().mapNotNull(::toPosition),
        people = dto?.people.orEmpty().mapNotNull(::toPerson),
    )

    fun <D, T> toPage(
        envelope: DispositionEnvelope<List<D?>>,
        requestedPage: Int,
        map: (D) -> T?,
    ): DispositionPage<T> {
        val items = envelope.result.orEmpty().filterNotNull().mapNotNull(map)
        val page = envelope.meta?.page ?: requestedPage
        val limit = envelope.meta?.limit
        // Without meta the best guess for "is there more" is a full page.
        val total = envelope.meta?.total ?: ((page - 1) * (limit ?: items.size) + items.size)
        val hasMore = if (envelope.meta?.total != null && limit != null) {
            page * limit < total
        } else {
            false
        }
        return DispositionPage(items = items, page = page, total = total, hasMore = hasMore)
    }

    // ---- requests ----

    fun toRecipientDto(recipient: DispositionRecipient): DispositionRecipientDto = when (recipient) {
        is DispositionRecipient.Person ->
            DispositionRecipientDto(kind = RECIPIENT_PERSON, userId = recipient.userId)
        is DispositionRecipient.Position ->
            DispositionRecipientDto(kind = RECIPIENT_POSITION, positionId = recipient.positionId)
    }

    fun toCreateRequest(
        nature: Nature?,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
        deadline: String?,
    ): DispositionCreateRequest = DispositionCreateRequest(
        mode = MODE_DIRECT,
        nature = nature?.takeIf { it != Nature.UNKNOWN }?.name,
        recipient = toRecipientDto(recipient),
        instruction = instruction.name,
        note = note?.trim()?.takeIf { it.isNotEmpty() },
        deadline = deadline?.takeIf { it.isNotBlank() },
    )

    fun toForwardRequest(
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
    ): DispositionForwardRequest = DispositionForwardRequest(
        recipient = toRecipientDto(recipient),
        instruction = instruction.name,
        note = note?.trim()?.takeIf { it.isNotEmpty() },
    )

    fun toCloseRequest(close: CloseDisposition): DispositionCloseRequest = when (close) {
        is CloseDisposition.Replied -> DispositionCloseRequest(
            result = DispositionResult.REPLIED.name,
            points = close.points,
            // Android never offers "Buat draf sendiri", so TU always drafts the reply.
            draftByHolder = false,
            decision = close.decision?.takeIf { it != Decision.UNKNOWN }?.name,
        )
        is CloseDisposition.Assigned -> DispositionCloseRequest(
            result = DispositionResult.ASSIGNED.name,
            points = close.points,
            assigneeIds = close.assigneeIds,
            draftByHolder = false,
        )
        is CloseDisposition.Executed -> DispositionCloseRequest(
            result = DispositionResult.EXECUTED.name,
            note = close.note,
            // An empty list would be sent as [], so it is dropped to keep the key out.
            proofs = close.proofs.takeIf { it.isNotEmpty() }?.map { DispositionFileDto(it.type.name, it.key) },
        )
        is CloseDisposition.Archived -> DispositionCloseRequest(
            result = DispositionResult.ARCHIVED.name,
            note = close.note?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun emptyLetter() = IncomingLetter(
        id = "",
        number = null,
        receivedDate = "",
        senderName = "",
        senderLetterNumber = null,
        senderLetterDate = "",
        subject = "",
        nature = Nature.UNKNOWN,
        letterTypeId = "",
        letterTypeName = "",
    )
}
