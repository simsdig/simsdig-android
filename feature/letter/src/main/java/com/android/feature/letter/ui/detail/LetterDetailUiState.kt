package com.android.feature.letter.ui.detail

import com.android.core.common.time.SchoolTimeZone
import com.android.feature.letter.domain.model.LetterDetail
import java.time.ZoneId

data class LetterDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letter: LetterDetail? = null,
    /** The zone the letter's dates are read in. */
    val schoolZone: ZoneId = SchoolTimeZone.FALLBACK,
    val error: String? = null,
    val canDeleteLetter: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val isDeleting: Boolean = false,
    /** The approver's answer whose note sheet is open. */
    val decisionSheet: RequestDecisionKind? = null,
    val isDeciding: Boolean = false,
    /** Set once a decision went through, so going back tells the inbox to reload. */
    val changed: Boolean = false,
    /** Who is signed in; RESUBMIT is the applicant's alone, so only they are offered the fix. */
    val currentUserId: String? = null,
) {
    val canRevise: Boolean
        get() = currentUserId != null && letter?.applicant?.id == currentUserId

    val canApprove: Boolean get() = letter?.can?.approve == true
    val canDecline: Boolean get() = letter?.can?.decline == true
    val hasDecisionActions: Boolean get() = canApprove || canDecline

    val steps: List<RequestStep>
        get() = letter?.let { requestSteps(it.stage, it.approvalStatus, it.fulfillment, it.appointment != null) }.orEmpty()

    /** Set only while the request is Dikembalikan; carries TU's note and the note per item. */
    val returnedNotice: ReturnedNotice? get() = letter?.returnedNotice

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
