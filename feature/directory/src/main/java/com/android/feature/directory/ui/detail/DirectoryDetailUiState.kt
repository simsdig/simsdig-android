package com.android.feature.directory.ui.detail

import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.model.DirectoryUserDetail

data class DirectoryDetailUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val detail: DirectoryUserDetail? = null,
    val error: String? = null,
    /** `manage:user` — the permission behind `PATCH /api/users/{userId}`, not behind this read. */
    val canEdit: Boolean = false,
) {
    val showError: Boolean get() = !loading && error != null && detail == null
}

sealed interface DirectoryDetailEffect {
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO,
    ) : DirectoryDetailEffect
}
