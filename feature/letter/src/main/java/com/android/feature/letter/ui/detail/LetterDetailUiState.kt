package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.LetterDetail

data class LetterDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letter: LetterDetail? = null,
    val error: String? = null,
    val canDeleteLetter: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val isDeleting: Boolean = false,
    /** The approver's answer whose note sheet is open. */
    val decisionSheet: RequestDecisionKind? = null,
    val isDeciding: Boolean = false,
    /** Set once a decision went through, so going back tells the inbox to reload. */
    val changed: Boolean = false
) {
    val canApprove: Boolean get() = letter?.can?.approve == true
    val canDecline: Boolean get() = letter?.can?.decline == true
    val hasDecisionActions: Boolean get() = canApprove || canDecline

    /** The request's answers worth a row; an empty answer is left out rather than shown as a dash. */
    val requestAnswers: List<Pair<String, String>>
        get() = letter?.answers.orEmpty().filter { it.second.isNotBlank() }
}

const val REQUEST_NOTE_MAX_LENGTH = 1000

enum class RequestDecisionKind(
    val title: String,
    val confirmLabel: String,
    val noteRequired: Boolean,
    val successMessage: String
) {
    APPROVE("Setujui Pengajuan", "Setujui", false, "Pengajuan disetujui"),
    DECLINE("Tolak Pengajuan", "Tolak", true, "Pengajuan ditolak")
}

sealed interface LetterDetailEffect {
    data class ShowToast(val message: String) : LetterDetailEffect
    data class ShowSuccess(val message: String) : LetterDetailEffect
    data object NavigateBack : LetterDetailEffect
    data class NavigateToRevise(val id: String) : LetterDetailEffect
    data object LetterDeleted : LetterDetailEffect
}
