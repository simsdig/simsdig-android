package com.android.feature.achievement.domain.model

/**
 * A partial write to one achievement: `null` on a field means "not part of this edit", so the
 * server leaves that column exactly as it stands.
 *
 * [attachmentKey] is the one field that needs three states rather than two, which is why it is
 * [AttachmentEdit] instead of a nullable string — see the doc on that type.
 */
data class UpdateAchievement(
    val id: String,
    val participantType: String? = null,
    val memberIds: List<String>? = null,
    val type: String? = null,
    val level: String? = null,
    val name: String? = null,
    val date: String? = null,
    val organizer: String? = null,
    val rank: Int? = null,
    /**
     * The documentation photo. A key replaces the stored one; `null` leaves it untouched. There is
     * deliberately no way to express "clear it" — CR-727 made the photo permanent once set, and the
     * absent case is also what lets a pre-CR-727 row that never had one be saved.
     */
    val photoKey: String? = null,
    val attachmentKey: AttachmentEdit = AttachmentEdit.Unchanged
) {

    /**
     * What this edit does to the certificate attachment.
     *
     * The certificate is evidence: anyone who may edit the record can attach or replace one, but
     * only a holder of `verify:achievement` may [Clear] it — Core answers anyone else with
     * `E-120006` (CR-727). Keeping [Unchanged] and [Clear] apart matters because they are the same
     * value on the wire only if you conflate an absent key with an explicit `null`, and those two
     * mean opposite things to the server.
     */
    sealed interface AttachmentEdit {
        /** Leave the stored certificate alone; the key never reaches the request. */
        data object Unchanged : AttachmentEdit

        /** Remove the stored certificate. Verifier-only, and refused server-side for anyone else. */
        data object Clear : AttachmentEdit

        /** Attach or replace with a freshly staged object key. */
        data class Set(val key: String) : AttachmentEdit
    }
}
