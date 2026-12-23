package com.android.feature.studentcard.ui.card

import android.net.Uri
import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardRefusal
import com.android.feature.studentcard.domain.model.StudentCardStatus

data class StudentCardUiState(
    val isLoading: Boolean = true,
    val isDownloading: Boolean = false,

    val eligibility: StudentCardEligibility? = null,

    val card: StudentCardDocument? = null,

    val refusal: StudentCardRefusal? = null,
) {

    val status: StudentCardStatus get() = eligibility?.status ?: StudentCardStatus.UNKNOWN

    val statusLabel: String? get() = status.label

    val canDownload: Boolean get() = card != null && !isDownloading

    /** What the student still has to fill in. Never empty while the server holds the card back. */
    val blockers: List<String>
        get() {
            val locked = eligibility?.takeIf { !it.eligible } ?: return emptyList()
            return buildList {
                if (locked.missingFieldCount > 0) add("${locked.missingFieldCount} isian profil masih kosong")
                if (locked.photoMissing) add("Foto profil belum ada")
                if (isEmpty()) add("Data profil belum lengkap")
            }
        }

    val showProfileAction: Boolean
        get() = blockers.isNotEmpty() || refusal?.fixableInApp == true

    val showRetryAction: Boolean get() = refusal?.retryable == true
}

sealed interface StudentCardEffect {

    data object NavigateToEditProfile : StudentCardEffect

    data object NavigateBack : StudentCardEffect

    data class CardSaved(val uri: Uri, val mimeType: String, val inDownloads: Boolean) : StudentCardEffect

    data class ShowToast(val message: String) : StudentCardEffect
}
