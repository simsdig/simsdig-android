package com.android.feature.profile.ui.loginhistory

import com.android.feature.profile.domain.model.LoginHistoryEntry

data class LoginHistoryUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val entries: List<LoginHistoryEntry> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
) {
    val hasMore: Boolean
        get() = entries.size < total

    val isEmpty: Boolean
        get() = !isLoading && error == null && entries.isEmpty()
}
