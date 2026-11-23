package com.android.feature.letter.ui.outgoing.detail

import com.android.feature.letter.domain.model.outgoing.OutgoingCan
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion

const val OUTGOING_NOTE_MAX_LENGTH = 2000

/** The answers the screen offers; which service call carries each one follows the letter's `can`. */
enum class OutgoingAction(
    val title: String,
    val confirmLabel: String,
    val noteRequired: Boolean,
    val successMessage: String,
) {
    FORWARD("Teruskan ke Kepala Sekolah", "Teruskan", false, "Draf diteruskan ke kepala sekolah"),
    APPROVE("Setujui Draf", "Setujui", false, "Draf disetujui"),
    RETURN("Kembalikan Draf", "Kembalikan", true, "Draf dikembalikan"),
    REJECT("Tolak Draf", "Tolak", true, "Draf ditolak");

    val isDestructive: Boolean get() = this == REJECT
}

data class OutgoingLetterDetailUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val detail: OutgoingLetterDetail? = null,
    /** The action whose note sheet is open. */
    val sheet: OutgoingAction? = null,
    val isSubmitting: Boolean = false,
    /** Set once an answer went through, so going back tells the inbox to reload. */
    val changed: Boolean = false,
    /** The version whose body the sheet shows. */
    val selectedVersion: OutgoingVersion? = null,
) {
    val can: OutgoingCan? get() = detail?.can

    val canReview: Boolean get() = can?.review == true
    val canDecide: Boolean get() = can?.decide == true

    val actions: List<OutgoingAction>
        get() = buildList {
            if (canReview) {
                add(OutgoingAction.FORWARD)
                add(OutgoingAction.RETURN)
            } else if (canDecide) {
                add(OutgoingAction.APPROVE)
                add(OutgoingAction.RETURN)
                add(OutgoingAction.REJECT)
            }
        }

    /** The one filled button: Teruskan under review, Setujui under a decision. */
    val primaryAction: OutgoingAction?
        get() = actions.firstOrNull { it == OutgoingAction.FORWARD || it == OutgoingAction.APPROVE }

    val secondaryActions: List<OutgoingAction>
        get() = actions.filter { it == OutgoingAction.RETURN || it == OutgoingAction.REJECT }
}

sealed interface OutgoingLetterDetailEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : OutgoingLetterDetailEffect
    data object NavigateBack : OutgoingLetterDetailEffect
}
