package com.android.feature.directory.ui.list

import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.core.common.user.editor.ProfileOption
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.model.Gender

data class DirectoryListUiState(
    val kind: DirectoryKind = DirectoryKind.STUDENT,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val people: List<DirectoryPerson> = emptyList(),
    val query: String = "",
    val selectedGender: Gender? = null,
    val selectedEmploymentStatus: ProfileOption? = null,
    val total: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
) {
    val isEmpty: Boolean get() = !loading && error == null && people.isEmpty()
    val showError: Boolean get() = !loading && error != null && people.isEmpty()
    val hasActiveFilter: Boolean get() = selectedGender != null || selectedEmploymentStatus != null
    val isBusy: Boolean get() = loading || refreshing || loadingMore
}

sealed interface DirectoryListEffect {
    data class NavigateToDetail(val profileId: String, val userId: String) : DirectoryListEffect
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO,
    ) : DirectoryListEffect
}
