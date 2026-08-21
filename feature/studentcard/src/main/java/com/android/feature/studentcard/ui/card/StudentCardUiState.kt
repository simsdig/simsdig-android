package com.android.feature.studentcard.ui.card

import android.net.Uri
import com.android.feature.studentcard.domain.model.CardBlocker
import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardRefusal
import com.android.feature.studentcard.domain.model.StudentCardStatus

/**
 * One screen, three shapes: loading, the card, or the reasons there is no card.
 *
 * There is deliberately no fourth "error" shape. A dropped connection and a refused letterhead land
 * in the same place — [refusal] — because from the reader's side both are the same sentence: here is
 * why you are not looking at your card. The only thing that differs is which action sits underneath.
 */
data class StudentCardUiState(
    val isLoading: Boolean = true,
    val isDownloading: Boolean = false,

    /** The card's own state. [StudentCardStatus.UNKNOWN] simply draws no badge. */
    val status: StudentCardStatus = StudentCardStatus.UNKNOWN,

    /** The two-sided PDF, once it has arrived. Null in every other shape. */
    val card: StudentCardDocument? = null,

    /** The completeness fields still empty, in the server's own words. */
    val blockers: List<CardBlocker> = emptyList(),

    /** Why there is no card, when the server or the network said so outright. */
    val refusal: StudentCardRefusal? = null,
) {

    /** The verbatim badge text — `Siap`, `Belum lengkap`, `Tidak Berlaku` — or none. */
    val statusLabel: String? get() = status.label

    /** The download action exists only once there are bytes to write. */
    val canDownload: Boolean get() = card != null && !isDownloading

    /** True while the screen has neither a card nor anything to say about why. */
    val isEmpty: Boolean get() = !isLoading && card == null && blockers.isEmpty() && refusal == null

    /**
     * Whether to offer the way to the profile form. Only the student's own record is theirs to
     * fix — a letterhead setting or a vacant signing position belongs to an administrator, and that
     * row stays an explanation.
     */
    val showProfileAction: Boolean
        get() = blockers.any { it.fixable } || refusal?.fixableInApp == true

    /** Whether asking again, unchanged, could plausibly work. */
    val showRetryAction: Boolean get() = refusal?.retryable == true
}

sealed interface StudentCardEffect {

    /** The profile form — where every completeness field and the photo are filled in. */
    data object NavigateToEditProfile : StudentCardEffect

    data object NavigateBack : StudentCardEffect

    /** The card is in Downloads; [uri] is what opens it. */
    data class CardSaved(val uri: Uri, val mimeType: String) : StudentCardEffect

    data class ShowToast(val message: String) : StudentCardEffect
}
