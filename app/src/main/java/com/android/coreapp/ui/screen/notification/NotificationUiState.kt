package com.android.coreapp.ui.screen.notification

import com.android.core.notification.domain.model.AppNotification

data class NotificationUiState(
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    // Why the last page after the first failed. Shown below the rows with Coba lagi.
    val loadMoreError: String? = null,
    val isEndReached: Boolean = false,
    val error: String? = null,
) {
    val isEmpty: Boolean get() = notifications.isEmpty() && !isLoading && error == null
}

sealed interface NotificationEffect {
    data class ShowToast(val message: String) : NotificationEffect
}
