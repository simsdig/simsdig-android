package com.android.coreapp.ui.screen.notification

import com.android.core.notification.domain.model.AppNotification

/**
 * State of the bell. Held above the sheet rather than inside it, because [unreadCount] paints the
 * badge on the Beranda header whether the sheet has ever been opened or not.
 */
data class NotificationUiState(
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isEndReached: Boolean = false,
    val error: String? = null,
) {
    /** The first load has nothing to show and no failure to explain — the empty state is honest. */
    val isEmpty: Boolean get() = notifications.isEmpty() && !isLoading && error == null
}

sealed interface NotificationEffect {
    data class ShowToast(val message: String) : NotificationEffect
}
