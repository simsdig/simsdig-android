package com.android.feature.achievement.ui

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementItemData
import com.android.feature.achievement.ui.components.AchievementStatus
import com.android.feature.achievement.ui.components.DropdownOption
import com.android.feature.achievement.ui.create.AchievementCreateActions
import com.android.feature.achievement.ui.create.AchievementCreateContent
import com.android.feature.achievement.ui.create.AchievementCreateUiState
import com.android.feature.achievement.ui.create.AchievementFormMode
import com.android.feature.achievement.ui.create.AchievementFormState
import com.android.feature.achievement.ui.detail.AchievementDetailContent
import com.android.feature.achievement.ui.detail.AchievementDetailData
import com.android.feature.achievement.ui.detail.AchievementDetailUiState
import com.android.feature.achievement.ui.list.AchievementListContent
import com.android.feature.achievement.ui.list.AchievementListUiState

// ============================================================================
// SG-38: every achievement surface at the three window widths, so what a tablet does to the
// card grid, the 16:9 documentation photo and the form column can be compared against the
// phone column beside it. No network here, so the photo slots fall back to their star icon.
// ============================================================================

private fun item(
    id: String,
    name: String,
    type: AchievementType,
    level: AchievementLevel,
    participantType: ParticipantType = ParticipantType.INDIVIDUAL,
    rank: Int? = 1,
    status: AchievementStatus = AchievementStatus.APPROVED,
) = AchievementItemData(
    id = id,
    name = name,
    type = type,
    level = level,
    participantType = participantType,
    year = "2026",
    organizer = "Dinas Pendidikan Provinsi Kalimantan Timur",
    rank = rank,
    memberNames = listOf("Nadia Putri", "Rafi Adhitama"),
    photoUrl = null,
    status = status,
)

private val filed = listOf(
    item("1", "Juara 1 Olimpiade Sains Nasional Bidang Biologi", AchievementType.SAINS, AchievementLevel.NASIONAL),
    item("2", "Juara 2 Festival Lomba Seni Siswa Nasional", AchievementType.SENI, AchievementLevel.PROVINSI, rank = 2),
    item(
        "3",
        "Finalis Kejuaraan Bola Basket Antar SMA",
        AchievementType.OLAHRAGA,
        AchievementLevel.KABUPATEN_KOTA,
        participantType = ParticipantType.TEAM,
        rank = 0,
        status = AchievementStatus.PENDING,
    ),
    item(
        "4",
        "Sekolah Adiwiyata Tingkat Provinsi",
        AchievementType.LAINNYA,
        AchievementLevel.PROVINSI,
        participantType = ParticipantType.SCHOOL,
        rank = null,
    ),
    item("5", "Juara 3 Lomba Cerdas Cermat Kimia", AchievementType.SAINS, AchievementLevel.KABUPATEN_KOTA, rank = 3),
)

@AdaptivePreviews
@Composable
private fun AchievementListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        AchievementListContent(
            uiState = AchievementListUiState(achievements = filed, filteredAchievements = filed),
            onSelectFilter = {},
            onRefresh = {},
            onNavigateBack = {},
            onNavigateToCreate = {},
            onOpenAchievement = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun AchievementListEmptyPreview() {
    CoreAppTheme(darkTheme = false) {
        AchievementListContent(
            uiState = AchievementListUiState(),
            onSelectFilter = {},
            onRefresh = {},
            onNavigateBack = {},
            onNavigateToCreate = {},
            onOpenAchievement = {},
        )
    }
}

/** A team submission, so the participant section and the certificate button are both on screen. */
@AdaptivePreviews
@Composable
private fun AchievementDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        AchievementDetailContent(
            uiState = AchievementDetailUiState(
                achievement = AchievementDetailData(
                    id = "3",
                    name = "Juara 1 Kejuaraan Bola Basket Antar SMA Se-Kalimantan",
                    type = AchievementType.OLAHRAGA,
                    level = AchievementLevel.PROVINSI,
                    participantType = ParticipantType.TEAM,
                    date = "12 Februari 2026",
                    organizer = "Dinas Pendidikan Provinsi Kalimantan Timur",
                    rankLabel = "Juara 1",
                    isRankNone = false,
                    memberNames = listOf("Nadia Putri", "Rafi Adhitama", "Bagas Nugroho"),
                    photoUrl = null,
                    attachmentUrl = "sertifikat.pdf",
                    status = AchievementStatus.APPROVED,
                    rejectionNote = null,
                ),
                canEdit = true,
            ),
            onRefresh = {},
            onNavigateBack = {},
        )
    }
}

/**
 * A school award, which has no participants at all and whose section is left out entirely — the
 * one detail layout whose card stack is shortest, and the one worth seeing at tablet width.
 */
@AdaptivePreviews
@Composable
private fun AchievementDetailSchoolPreview() {
    CoreAppTheme(darkTheme = false) {
        AchievementDetailContent(
            uiState = AchievementDetailUiState(
                achievement = AchievementDetailData(
                    id = "4",
                    name = "Sekolah Adiwiyata Tingkat Provinsi",
                    type = AchievementType.LAINNYA,
                    level = AchievementLevel.PROVINSI,
                    participantType = ParticipantType.SCHOOL,
                    date = "3 Maret 2026",
                    organizer = "Dinas Lingkungan Hidup Provinsi",
                    rankLabel = null,
                    isRankNone = false,
                    memberNames = emptyList(),
                    photoUrl = null,
                    attachmentUrl = null,
                    status = AchievementStatus.APPROVED,
                    rejectionNote = null,
                ),
            ),
            onRefresh = {},
            onNavigateBack = {},
        )
    }
}

private val noActions = AchievementCreateActions(
    onUpdateParticipantType = {},
    onUpdateMembers = {},
    onUpdateType = {},
    onUpdateLevel = {},
    onUpdateName = {},
    onUpdateOrganizer = {},
    onUpdateRank = {},
    onUpdateNoRank = {},
    onSelectDate = {},
    onRemovePhoto = {},
    onRemoveAttachment = {},
    onSubmit = {},
    onNavigateBack = {},
)

/** Creating a team submission: the member picker, both upload slots and the submit button. */
@AdaptivePreviews
@Composable
private fun AchievementCreateContentPreview() {
    CoreAppTheme(darkTheme = false) {
        AchievementCreateContent(
            uiState = AchievementCreateUiState(
                formState = AchievementFormState(
                    participantType = ParticipantType.TEAM,
                    members = listOf("u2"),
                    type = AchievementType.OLAHRAGA,
                    level = AchievementLevel.PROVINSI,
                    name = "Juara 1 Kejuaraan Bola Basket Antar SMA",
                    organizer = "Dinas Pendidikan Provinsi Kalimantan Timur",
                    rank = "1",
                    date = "2026-02-12",
                ),
                memberCandidates = listOf(
                    DropdownOption("u2", "Rafi Adhitama"),
                    DropdownOption("u3", "Bagas Nugroho"),
                ),
            ),
            actions = noActions,
            onPickPhoto = {},
            onPickAttachment = {},
        )
    }
}

/** Editing: the photo is already held and cannot be cleared, so the slot shows "Ganti Foto". */
@AdaptivePreviews
@Composable
private fun AchievementEditContentPreview() {
    CoreAppTheme(darkTheme = false) {
        AchievementCreateContent(
            uiState = AchievementCreateUiState(
                mode = AchievementFormMode.Edit("3"),
                formState = AchievementFormState(
                    participantType = ParticipantType.INDIVIDUAL,
                    type = AchievementType.SAINS,
                    level = AchievementLevel.NASIONAL,
                    name = "Juara 1 Olimpiade Sains Nasional Bidang Biologi",
                    organizer = "Kementerian Pendidikan",
                    rank = "1",
                    date = "2026-05-20",
                    photoFileName = "dokumentasi.jpg",
                    photoKey = "achievement/dokumentasi.jpg",
                    photoUrl = "https://example.invalid/dokumentasi.jpg",
                    storedPhotoKey = "achievement/dokumentasi.jpg",
                ),
            ),
            actions = noActions,
            onPickPhoto = {},
            onPickAttachment = {},
        )
    }
}
