package com.android.feature.letter

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.DeadlineState
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionCan
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.disposition.DispositionStatus
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.PositionOption
import com.android.feature.letter.domain.model.disposition.RecipientOptions
import com.android.feature.letter.domain.repository.DispositionRepository

data class DisposeCall(
    val incomingLetterId: String,
    val nature: Nature?,
    val recipient: DispositionRecipient,
    val instruction: Instruction,
    val note: String?,
    val deadline: String?,
)

data class ForwardCall(
    val dispositionId: String,
    val recipient: DispositionRecipient,
    val instruction: Instruction,
    val note: String?,
)

class FakeDispositionRepository : DispositionRepository {

    val listCalls = mutableListOf<Triple<DispositionListView, Boolean, Int>>()
    val pendingCalls = mutableListOf<Int>()
    val optionCalls = mutableListOf<String?>()
    val disposed = mutableListOf<DisposeCall>()
    val forwarded = mutableListOf<ForwardCall>()
    val closed = mutableListOf<Pair<String, CloseDisposition>>()

    var rolesAnswer: () -> Resource<DispositionRoles> = { Resource.Success(roles()) }
    var listAnswer: (DispositionListView, Boolean, Int) -> Resource<DispositionPage<DispositionListItem>> =
        { _, _, page -> Resource.Success(DispositionPage(emptyList(), page, 0, false)) }
    var pendingAnswer: (Int) -> Resource<DispositionPage<IncomingLetter>> =
        { page -> Resource.Success(DispositionPage(emptyList(), page, 0, false)) }
    var letterAnswer: () -> Resource<IncomingLetter> = { Resource.Success(incomingLetter()) }
    var viewAnswer: () -> Resource<DispositionView> = { Resource.Success(dispositionView()) }
    var optionsAnswer: (String?) -> Resource<RecipientOptions> = { Resource.Success(RecipientOptions(emptyList(), emptyList())) }
    var disposeAnswer: () -> Resource<Disposition> = { Resource.Success(dispositionDetail()) }
    var forwardAnswer: () -> Resource<Disposition> = { Resource.Success(dispositionDetail()) }
    var closeAnswer: () -> Resource<Disposition> = { Resource.Success(dispositionDetail()) }

    override suspend fun getRoles() = rolesAnswer()

    override suspend fun getDispositions(view: DispositionListView, overdueOnly: Boolean, page: Int): Resource<DispositionPage<DispositionListItem>> {
        listCalls += Triple(view, overdueOnly, page)
        return listAnswer(view, overdueOnly, page)
    }

    override suspend fun getPendingLetters(page: Int): Resource<DispositionPage<IncomingLetter>> {
        pendingCalls += page
        return pendingAnswer(page)
    }

    override suspend fun getIncomingLetter(incomingLetterId: String) = letterAnswer()

    override suspend fun getLetterDisposition(incomingLetterId: String) = viewAnswer()

    override suspend fun getRecipientOptions(search: String?): Resource<RecipientOptions> {
        optionCalls += search
        return optionsAnswer(search)
    }

    override suspend fun disposeLetter(
        incomingLetterId: String,
        nature: Nature?,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
        deadline: String?,
    ): Resource<Disposition> {
        disposed += DisposeCall(incomingLetterId, nature, recipient, instruction, note, deadline)
        return disposeAnswer()
    }

    override suspend fun forwardDisposition(
        dispositionId: String,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
    ): Resource<Disposition> {
        forwarded += ForwardCall(dispositionId, recipient, instruction, note)
        return forwardAnswer()
    }

    override suspend fun closeDisposition(dispositionId: String, close: CloseDisposition): Resource<Disposition> {
        closed += dispositionId to close
        return closeAnswer()
    }

    override suspend fun commentDisposition(dispositionId: String, body: String): Resource<Disposition> =
        Resource.Success(dispositionDetail())
}

fun roles(
    principal: Boolean = false,
    watch: Boolean = false,
    tu: Boolean = false,
) = DispositionRoles(tu = tu, reader = true, principal = principal, coordinator = false, watch = watch)

fun incomingLetter(
    id: String = "il-1",
    nature: Nature = Nature.URGENT,
    letterTypeId: String = "ltd-incoming-general",
    followUpEffect: String? = null,
    subject: String = "Undangan rapat",
) = IncomingLetter(
    id = id,
    number = "012/SM/2026",
    receivedDate = "2026-11-22",
    senderName = "Dinas Pendidikan",
    senderLetterNumber = "B/1",
    senderLetterDate = "2026-11-20",
    subject = subject,
    nature = nature,
    letterTypeId = letterTypeId,
    letterTypeName = "Surat",
    followUpEffect = followUpEffect,
)

fun dispositionItem(
    id: String = "d-1",
    letterId: String = "il-1",
    holder: Person? = Person("u-5", "Pak Budi"),
    deadline: String? = "2026-11-27",
) = DispositionListItem(
    id = id,
    status = DispositionStatus.OPEN,
    result = null,
    decision = null,
    instruction = Instruction.FOLLOW_UP,
    deadline = deadline,
    deadlineState = DeadlineState.ON_TRACK,
    holder = holder,
    draftByHolder = false,
    pointsSentAt = null,
    closedAt = null,
    createdAt = "2026-11-23T01:00:00.000Z",
    updatedAt = "2026-11-23T01:00:00.000Z",
    letter = incomingLetter(id = letterId),
)

fun dispositionDetail(item: DispositionListItem = dispositionItem()) = Disposition(
    item = item,
    note = null,
    inputMode = "DIRECT",
    disposedBy = null,
    createdBy = null,
    sheetScans = emptyList(),
    points = null,
    assignees = emptyList(),
    resultNote = null,
    proofs = emptyList(),
    events = emptyList(),
    replyLetter = null,
)

fun can(
    dispose: Boolean = false,
    forward: Boolean = false,
    close: Boolean = false,
    comment: Boolean = false,
) = DispositionCan(
    dispose = dispose, record = false, forward = forward, close = close, replaceRecipient = false,
    changeDeadline = false, comment = comment, recordMeeting = false, draftReply = false,
)

fun dispositionView(
    disposition: Disposition? = dispositionDetail(),
    can: DispositionCan = can(forward = true, close = true),
    defaultDeadlines: Map<Nature, String>? = null,
) = DispositionView(disposition, can, defaultDeadlines)

fun position(id: String, name: String, holder: Person?) = PositionOption(id, name, holder)
