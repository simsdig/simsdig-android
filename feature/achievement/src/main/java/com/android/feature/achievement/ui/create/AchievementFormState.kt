package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType

data class AchievementFormState(
    val participantType: ParticipantType? = null,
    /** Teammate user ids for a GROUP submission, NOT including the current (self) user. */
    val members: List<String> = emptyList(),
    val type: AchievementType? = null,
    val level: AchievementLevel? = null,
    val name: String = "",
    val organizer: String = "",
    /**
     * Raw digits as typed. "0" is a filled-in field, not an empty one — see
     * [com.android.feature.achievement.domain.model.AchievementRank]. The "Tidak ada peringkat"
     * checkbox is derived from this value rather than kept beside it, so the two cannot disagree.
     */
    val rank: String = "",
    val date: String = "",
    val photoFileName: String = "",
    val photoKey: String? = null,
    /**
     * What the photo slot previews — the staged url of a fresh upload, or the one the record was
     * read with. Display only: a save sends [photoKey] alone, because CR-745 left the server one
     * column per file and it derives the url from the key itself.
     */
    val photoUrl: String? = null,
    val attachmentFileName: String = "",
    val attachmentKey: String? = null,
    /** The certificate's preview url, on the same display-only terms as [photoUrl]. */
    val attachmentUrl: String? = null,
    /**
     * The photo key the record was loaded with, so a save can tell a replacement from a
     * restatement and send the key only when it actually changed. Null on a create, and also on an
     * edit of a row saved before the photo became mandatory (CR-727) — those stay editable.
     */
    val storedPhotoKey: String? = null,
    /** The certificate key the record was loaded with; null when it carries none. */
    val storedAttachmentKey: String? = null
) {

    /** True once a photo is attached — a freshly staged one, or the one already on the record. */
    val hasPhoto: Boolean get() = !photoKey.isNullOrBlank()

    /** True when the record arrived with a certificate that a verifier could still clear. */
    val hasStoredAttachment: Boolean get() = !storedAttachmentKey.isNullOrBlank()
}
