package com.android.feature.achievement.domain.model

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
    val photoKey: String? = null,
    val attachmentKey: AttachmentEdit = AttachmentEdit.Unchanged
) {

    sealed interface AttachmentEdit {
        data object Unchanged : AttachmentEdit

        data object Clear : AttachmentEdit

        data class Set(val key: String) : AttachmentEdit
    }
}
