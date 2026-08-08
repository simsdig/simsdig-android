package com.android.coreapp.ui.screen.notification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.usecase.ClearNotificationsUseCase
import com.android.core.notification.domain.usecase.DeleteNotificationUseCase
import com.android.core.notification.domain.usecase.GetNotificationsUseCase
import com.android.core.notification.domain.usecase.MarkAllNotificationsReadUseCase
import com.android.core.notification.domain.usecase.MarkNotificationReadUseCase
import com.android.core.notification.push.PushInboxEvent
import com.android.core.notification.push.PushNavigationEvent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure MVVM (no MVI Event/onEvent): immutable state, intents as public functions, one-off messages
 * on an effect channel.
 *
 * Opening a row does **not** navigate from here. It hands the row to [PushNavigationEvent], the same
 * channel a tapped system notification travels on, so both taps resolve through `PushRouteResolver`
 * and there is only ever one type-to-screen table in the app.
 */
class NotificationViewModel(
    private val getNotifications: GetNotificationsUseCase,
    private val markRead: MarkNotificationReadUseCase,
    private val markAllRead: MarkAllNotificationsReadUseCase,
    private val deleteNotification: DeleteNotificationUseCase,
    private val clearNotifications: ClearNotificationsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<NotificationEffect>()
    val effect = _effect.receiveAsFlow()

    private var loadedPages = 0

    init {
        // The first page is fetched before anything is opened: it is what the badge is counted from.
        refresh()

        viewModelScope.launch {
            PushInboxEvent.arrivals.collect { refresh() }
        }
    }

    /** Reloads from page one. Called on open, on pull-to-refresh, and on a foreground push. */
    fun refresh() {
        loadedPages = 0
        _uiState.update { it.copy(isEndReached = false, error = null) }
        loadPage(page = 1)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || state.isEndReached) return
        loadPage(page = loadedPages + 1)
    }

    /**
     * Marks the row read and asks the nav graph to open it, in that order but without waiting: the
     * read flag is bookkeeping and the user asked for a screen. A failed write leaves the row unread
     * on the server and the next refresh puts the dot back, which is the honest outcome.
     */
    fun open(notification: AppNotification) {
        PushNavigationEvent.emit(notification.toPushMessage())
        if (notification.isRead) return

        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map {
                    if (it.id == notification.id) it.copy(isRead = true) else it
                },
                unreadCount = (state.unreadCount - 1).coerceAtLeast(0),
            )
        }
        viewModelScope.launch { markRead(notification.id) }
    }

    fun markAllAsRead() {
        val previous = _uiState.value
        if (previous.unreadCount == 0) return

        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map { it.copy(isRead = true) },
                unreadCount = 0,
            )
        }
        viewModelScope.launch {
            if (!markAllRead()) {
                // Put the inbox back exactly as it was; a badge that clears on a failed write would
                // hide unread rows until the next launch.
                _uiState.update {
                    it.copy(notifications = previous.notifications, unreadCount = previous.unreadCount)
                }
                _effect.trySend(NotificationEffect.ShowToast("Gagal menandai semua notifikasi"))
            }
        }
    }

    /**
     * Removes one row. Optimistic like the read flags, but with the restore that those do not need:
     * a row that only disappeared on screen would return on the next refresh, which reads as the
     * delete having been ignored rather than having failed.
     */
    fun delete(notification: AppNotification) {
        val previous = _uiState.value
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.filterNot { it.id == notification.id },
                unreadCount =
                    if (notification.isRead) state.unreadCount
                    else (state.unreadCount - 1).coerceAtLeast(0),
            )
        }
        viewModelScope.launch {
            if (!deleteNotification(notification.id)) {
                _uiState.update {
                    it.copy(
                        notifications = previous.notifications,
                        unreadCount = previous.unreadCount,
                    )
                }
                _effect.trySend(NotificationEffect.ShowToast("Gagal menghapus notifikasi"))
            }
        }
    }

    /** Empties the inbox. The caller is expected to have confirmed this — nothing here asks. */
    fun clearAll() {
        val previous = _uiState.value
        if (previous.notifications.isEmpty()) return

        val previousPages = loadedPages
        _uiState.update {
            it.copy(notifications = emptyList(), unreadCount = 0, isEndReached = true)
        }
        loadedPages = 1
        viewModelScope.launch {
            if (!clearNotifications()) {
                loadedPages = previousPages
                _uiState.update {
                    it.copy(
                        notifications = previous.notifications,
                        unreadCount = previous.unreadCount,
                        isEndReached = previous.isEndReached,
                    )
                }
                _effect.trySend(NotificationEffect.ShowToast("Gagal mengosongkan notifikasi"))
            }
        }
    }

    private fun loadPage(page: Int) {
        viewModelScope.launch {
            getNotifications(page = page, limit = PAGE_SIZE).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        if (page == 1) it.copy(isLoading = true) else it.copy(isLoadingMore = true)
                    }

                    is Resource.Success -> {
                        val incoming = resource.data?.items.orEmpty()
                        loadedPages = page
                        _uiState.update { state ->
                            state.copy(
                                notifications =
                                    if (page == 1) incoming else state.notifications + incoming,
                                unreadCount = resource.data?.unreadCount ?: state.unreadCount,
                                isLoading = false,
                                isLoadingMore = false,
                                isEndReached = incoming.size < PAGE_SIZE,
                                error = null,
                            )
                        }
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                // A failed page two keeps what page one already showed; only a
                                // failed first page has nothing to render but the message.
                                error = if (page == 1) resource.message else it.error,
                            )
                        }
                        if (page > 1) {
                            _effect.trySend(
                                NotificationEffect.ShowToast(
                                    resource.message ?: "Gagal memuat notifikasi"
                                )
                            )
                        }
                    }

                    is Resource.Idle -> Unit
                }
            }
        }
    }

    private companion object {
        /** Core defaults every list route to 10 rows, so the limit is always sent (AND-84). */
        const val PAGE_SIZE = 20
    }
}
