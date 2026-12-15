package com.android.feature.letter.domain.model.outgoing

import com.android.feature.letter.domain.model.LetterFile
import com.android.feature.letter.domain.model.Person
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
    val signedFile: LetterFile?,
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
    val file: LetterFile?,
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
    val draftFile: LetterFile?,
    /** Oldest first. */
    val versions: List<OutgoingVersion>,
    /** Oldest first. */
    val events: List<OutgoingEvent>,
    val can: OutgoingCan,
) {
    val id: String get() = item.id
    val status: OutgoingLetterStatus get() = item.status
    val signedFile: LetterFile? get() = item.signedFile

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
