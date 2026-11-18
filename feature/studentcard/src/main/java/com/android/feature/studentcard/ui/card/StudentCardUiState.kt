package com.android.feature.studentcard.ui.card

import android.net.Uri
import com.android.feature.studentcard.domain.model.CardBlocker
import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardRefusal
import com.android.feature.studentcard.domain.model.StudentCardStatus

data class StudentCardUiState(
    val isLoading: Boolean = true,
    val isDownloading: Boolean = false,

    val status: StudentCardStatus = StudentCardStatus.UNKNOWN,

    val card: StudentCardDocument? = null,

    val blockers: List<CardBlocker> = emptyList(),

    val refusal: StudentCardRefusal? = null,
) {

    val statusLabel: String? get() = status.label

    val canDownload: Boolean get() = card != null && !isDownloading

    val isEmpty: Boolean get() = !isLoading && card == null && blockers.isEmpty() && refusal == null

    val showProfileAction: Boolean
        get() = blockers.any { it.fixable } || refusal?.fixableInApp == true

    val showRetryAction: Boolean get() = refusal?.retryable == true
}

sealed interface StudentCardEffect {

    data object NavigateToEditProfile : StudentCardEffect

    data object NavigateBack : StudentCardEffect

    data class CardSaved(val uri: Uri, val mimeType: String, val inDownloads: Boolean) : StudentCardEffect

    data class ShowToast(val message: String) : StudentCardEffect
}
