package com.android.coreapp.ui.screen.notification

import com.android.core.notification.domain.model.AppNotification

data class NotificationUiState(
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    // Why the last page after the first failed. Shown below the rows with Coba lagi.
    val loadMoreError: String? = null,
    // Counts every page that landed. Load-more re-arms on it: a page of ids already shown, or a delete,
    // would leave or move the row count without telling a landed page from a failed one.
    val pagesLanded: Int = 0,
    val isEndReached: Boolean = false,
    val error: String? = null,
) {
    val isEmpty: Boolean get() = notifications.isEmpty() && !isLoading && error == null
    val isBusy: Boolean get() = isLoading || isLoadingMore
}

sealed interface NotificationEffect {
    data class ShowToast(val message: String) : NotificationEffect
}
