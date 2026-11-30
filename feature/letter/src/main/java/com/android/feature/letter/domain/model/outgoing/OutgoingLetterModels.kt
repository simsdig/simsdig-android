package com.android.feature.letter.domain.model.outgoing

import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.request.LetterValidity

data class OutgoingRoles(
    val tu: Boolean,
    val principal: Boolean,
    val coordinator: Boolean,
    val watch: Boolean,
    val drafter: Boolean,
)

data class OutgoingLetterListItem(
    val id: String,
    val source: OutgoingSource,
    val status: OutgoingLetterStatus,
    val subject: String,
    val recipient: String,
    val number: String?,
    val letterDate: String?,
    val letterTypeId: String,
    val letterTypeName: String,
    val createdBy: Person?,
    val approvedBy: Person?,
    val signedFile: DispositionFile?,
    val dispositionId: String?,
    val letterId: String?,
    val completedAt: String?,
    val createdAt: String,
    val updatedAt: String,
    /** Whether the signed letter still holds; null when its type has no validity rule. */
    val validity: LetterValidity? = null,
)

data class OutgoingVersion(
    val id: String,
    val number: Int,
    val reason: VersionReason,
    val body: String,
    val file: DispositionFile?,
    val note: String?,
    val author: Person?,
    val createdAt: String,
)

data class OutgoingEvent(
    val id: String,
    val kind: OutgoingEventKind,
    val actor: Person?,
    val note: String?,
    val versionNumber: Int?,
    val createdAt: String,
)

data class OutgoingCan(
    val edit: Boolean,
    val submit: Boolean,
    val review: Boolean,
    val decide: Boolean,
    val number: Boolean,
    val changeSignature: Boolean,
    val complete: Boolean,
    val share: Boolean,
    val cancel: Boolean,
    val invalidate: Boolean,
)

data class OutgoingLetterDetail(
    val item: OutgoingLetterListItem,
    /** Sanitized HTML; may still hold the `{{surat.nomor}}` style placeholders. */
    val body: String,
    val draftFile: DispositionFile?,
    /** Oldest first. */
    val versions: List<OutgoingVersion>,
    /** Oldest first. */
    val events: List<OutgoingEvent>,
    val can: OutgoingCan,
) {
    val id: String get() = item.id
    val status: OutgoingLetterStatus get() = item.status
    val signedFile: DispositionFile? get() = item.signedFile

    /** The note of the newest return, shown to the author while the letter is returned. */
    val lastReturnNote: String?
        get() = if (!status.isReturned) {
            null
        } else {
            versions
                .filter { it.reason.isReturn }
                .maxByOrNull { it.number }
                ?.note
                ?.takeIf { it.isNotBlank() }
        }
}

/**
 * The coordinator's answer on a draft waiting for review. Android offers only Forward and Return;
 * the coordinator's CORRECT (return with an edited text or an uploaded concept) stays web-only (SG-497).
 */
sealed interface ReviewAction {
    data class Forward(val note: String? = null) : ReviewAction
    data class Return(val note: String) : ReviewAction
}

/** The principal's answer on a draft waiting for approval. */
sealed interface DecisionAction {
    data class Approve(val note: String? = null) : DecisionAction
    data class Return(val note: String) : DecisionAction
    data class Reject(val note: String) : DecisionAction
}
