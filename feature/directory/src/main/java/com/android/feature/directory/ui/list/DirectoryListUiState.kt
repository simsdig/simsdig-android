package com.android.feature.directory.ui.list

import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.core.common.user.editor.ProfileOption
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.model.Gender

data class DirectoryListUiState(
    val kind: DirectoryKind = DirectoryKind.STUDENT,
    /** First-page load with nothing on screen yet. */
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    /** Appending the next page — the list stays visible with a spinner at the bottom. */
    val loadingMore: Boolean = false,
    val people: List<DirectoryPerson> = emptyList(),
    val query: String = "",
    /** null = "Semua". */
    val selectedGender: Gender? = null,
    val selectedEmploymentStatus: ProfileOption? = null,
    val total: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
) {
    val isEmpty: Boolean get() = !loading && error == null && people.isEmpty()
    val showError: Boolean get() = !loading && error != null && people.isEmpty()
    val hasActiveFilter: Boolean get() = selectedGender != null || selectedEmploymentStatus != null
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface DirectoryListEffect {
    data class NavigateToDetail(val profileId: String, val userId: String) : DirectoryListEffect
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO,
    ) : DirectoryListEffect
}
