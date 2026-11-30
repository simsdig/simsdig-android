package com.android.feature.letter.domain.model.disposition

const val DATA_REQUEST_LETTER_TYPE_ID = "ltd-incoming-data-request"
const val ROOM_BOOKING_EFFECT = "ROOM_BOOKING"

data class Person(val id: String, val name: String)

/** [holder] is null when nobody holds the position, which makes it impossible to dispose to. */
data class PositionOption(val id: String, val name: String, val holder: Person?) {
    val isVacant: Boolean get() = holder == null
}

data class RecipientOptions(
    val positions: List<PositionOption>,
    val people: List<Person>,
)

data class DispositionRoles(
    val tu: Boolean,
    val reader: Boolean,
    val principal: Boolean,
    val coordinator: Boolean,
    val watch: Boolean,
)

data class DispositionFile(val type: DispositionFileType, val key: String)

data class ReplyLetter(val id: String, val status: OutgoingLetterStatus)

data class IncomingLetter(
    val id: String,
    val number: String?,
    val receivedDate: String,
    val senderName: String,
    val senderLetterNumber: String?,
    val senderLetterDate: String,
    val subject: String,
    val nature: Nature,
    val letterTypeId: String,
    val letterTypeName: String,
    // Only the detail endpoint carries it; list rows leave it null.
    val followUpEffect: String? = null,
    val scans: List<DispositionFile> = emptyList(),
) {
    val isDataRequest: Boolean get() = letterTypeId == DATA_REQUEST_LETTER_TYPE_ID

    val isLoan: Boolean get() = followUpEffect == ROOM_BOOKING_EFFECT

    /** Closing as Dibalas needs a Diizinkan/Ditolak decision for these letters. */
    val needsDecision: Boolean get() = isDataRequest || isLoan
}

data class DispositionEvent(
    val id: String,
    val kind: EventKind,
    val actor: Person?,
    val recipient: Person?,
    val previousHolder: Person?,
    val recipientPositionName: String?,
    val instruction: Instruction?,
    val note: String?,
    val deadline: String?,
    val result: DispositionResult?,
    val createdAt: String,
)

/** What the inbox lists show; events are not part of it. */
data class DispositionListItem(
    val id: String,
    val status: DispositionStatus,
    val result: DispositionResult?,
    val decision: Decision?,
    val instruction: Instruction,
    val deadline: String?,
    val deadlineState: DeadlineState,
    val holder: Person?,
    val draftByHolder: Boolean,
    val pointsSentAt: String?,
    val closedAt: String?,
    val createdAt: String,
    val updatedAt: String,
    val letter: IncomingLetter,
)

data class Disposition(
    val item: DispositionListItem,
    val note: String?,
    val inputMode: String?,
    val disposedBy: Person?,
    val createdBy: Person?,
    val sheetScans: List<DispositionFile>,
    val points: String?,
    val assignees: List<Person>,
    val resultNote: String?,
    val proofs: List<DispositionFile>,
    val events: List<DispositionEvent>,
    val replyLetter: ReplyLetter?,
) {
    val id: String get() = item.id
    val status: DispositionStatus get() = item.status
    val result: DispositionResult? get() = item.result
    val deadlineState: DeadlineState get() = item.deadlineState

    val wasForwarded: Boolean get() = events.any { it.kind == EventKind.FORWARDED }
}

data class DispositionCan(
    val dispose: Boolean,
    val record: Boolean,
    val forward: Boolean,
    val close: Boolean,
    val replaceRecipient: Boolean,
    val changeDeadline: Boolean,
    val comment: Boolean,
    val recordMeeting: Boolean,
    val draftReply: Boolean,
)

/** [defaultDeadlines] is keyed by nature and holds ISO dates (yyyy-MM-dd). */
data class DispositionView(
    val disposition: Disposition?,
    val can: DispositionCan,
    val defaultDeadlines: Map<Nature, String>?,
)

data class DispositionPage<T>(
    val items: List<T>,
    val page: Int,
    val total: Int,
    val hasMore: Boolean,
)

sealed class DispositionRecipient {
    data class Person(val userId: String) : DispositionRecipient()
    data class Position(val positionId: String) : DispositionRecipient()
}

sealed class CloseDisposition {
    data class Replied(val points: String, val decision: Decision? = null) : CloseDisposition()
    data class Assigned(val points: String, val assigneeIds: List<String>) : CloseDisposition()
    data class Executed(val note: String, val proofs: List<DispositionFile> = emptyList()) : CloseDisposition()
    data class Archived(val note: String? = null) : CloseDisposition()
}
