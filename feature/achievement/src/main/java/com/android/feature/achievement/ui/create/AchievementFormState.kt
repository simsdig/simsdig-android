package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType

data class AchievementFormState(
    val participantType: ParticipantType? = null,
    val members: List<String> = emptyList(),
    val type: AchievementType? = null,
    val level: AchievementLevel? = null,
    val name: String = "",
    val organizer: String = "",
    val rank: String = "",
    val date: String = "",
    val photoFileName: String = "",
    val photoKey: String? = null,
    val photoUrl: String? = null,
    val attachmentFileName: String = "",
    val attachmentKey: String? = null,
    val attachmentUrl: String? = null,
    val storedPhotoKey: String? = null,
    val storedAttachmentKey: String? = null
) {

    val hasPhoto: Boolean get() = !photoKey.isNullOrBlank()

    val hasStoredAttachment: Boolean get() = !storedAttachmentKey.isNullOrBlank()
}
