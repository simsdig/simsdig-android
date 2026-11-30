package com.android.feature.achievement.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementItemData
import com.android.feature.achievement.ui.components.AchievementStatus
import com.android.feature.achievement.ui.components.AchievementStatusFilter
import com.android.feature.achievement.ui.detail.AchievementDetailContent
import com.android.feature.achievement.ui.detail.AchievementDetailData
import com.android.feature.achievement.ui.detail.AchievementDetailUiState
import com.android.feature.achievement.ui.detail.RejectDialogState
import com.android.feature.achievement.ui.list.AchievementListContent
import com.android.feature.achievement.ui.list.AchievementListUiState

private val pending = AchievementDetailData(
    id = "contoh",
    name = "Juara 1 Olimpiade Sains Nasional",
    type = AchievementType.SAINS,
    level = AchievementLevel.NASIONAL,
    participantType = ParticipantType.INDIVIDUAL,
    date = "10 Mei 2026",
    organizer = "Kemendikbud",
    rankLabel = "Juara 1",
    isRankNone = false,
    memberNames = listOf("Aulia Rahma"),
    photoUrl = null,
    attachmentUrl = null,
    status = AchievementStatus.PENDING,
    rejectionNote = null
)

private val verifierView = AchievementDetailUiState(
    achievement = pending,
    canEdit = true,
    canVerify = true,
    canDelete = true
)

private val rows = listOf(
    AchievementItemData(
        id = "1",
        name = "Juara 1 Olimpiade Sains Nasional",
        type = AchievementType.SAINS,
        level = AchievementLevel.NASIONAL,
        participantType = ParticipantType.INDIVIDUAL,
        year = "2026",
        organizer = "Kemendikbud",
        rank = 1,
        memberNames = listOf("Aulia Rahma"),
        photoUrl = null,
        status = AchievementStatus.PENDING
    ),
    AchievementItemData(
        id = "2",
        name = "Juara 2 Lomba Basket Antar Sekolah",
        type = AchievementType.OLAHRAGA,
        level = AchievementLevel.KABUPATEN_KOTA,
        participantType = ParticipantType.TEAM,
        year = "2026",
        organizer = "Dinas Pendidikan",
        rank = 2,
        memberNames = listOf("Bima", "Raka"),
        photoUrl = null,
        status = AchievementStatus.APPROVED
    )
)

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class ScreenPreviews

@ScreenPreviews
@Composable
private fun VerifierPendingDetailPreview() {
    CoreAppTheme {
        AchievementDetailContent(uiState = verifierView, onRefresh = {}, onNavigateBack = {})
    }
}

@ScreenPreviews
@Composable
private fun RejectDialogPreview() {
    CoreAppTheme {
        AchievementDetailContent(
            uiState = verifierView.copy(
                rejectDialog = RejectDialogState(
                    isVisible = true,
                    note = "",
                    error = "Alasan penolakan wajib diisi"
                )
            ),
            onRefresh = {},
            onNavigateBack = {}
        )
    }
}

@ScreenPreviews
@Composable
private fun VerifierListPreview() {
    CoreAppTheme {
        AchievementListContent(
            uiState = AchievementListUiState(
                achievements = rows,
                isVerifier = true,
                selectedStatus = AchievementStatusFilter.PENDING
            ),
            onSelectFilter = {},
            onSelectStatus = {},
            onRefresh = {},
            onNavigateBack = {},
            onNavigateToCreate = {},
            onOpenAchievement = {}
        )
    }
}
