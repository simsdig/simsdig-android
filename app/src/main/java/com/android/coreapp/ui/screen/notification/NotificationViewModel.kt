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

    // A refresh starts a new generation, and a page still in flight from the old one is dropped instead
    // of landing on, or failing under, the list the refresh brought.
    private var generation = 0

    init {
        refresh()

        viewModelScope.launch {
            PushInboxEvent.arrivals.collect { refresh() }
        }
    }

    fun refresh() {
        generation++
        loadedPages = 0
        _uiState.update {
            it.copy(isEndReached = false, error = null, isLoadingMore = false, loadMoreError = null)
        }
        loadPage(page = 1)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || state.isEndReached) return
        loadPage(page = loadedPages + 1)
    }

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
                _uiState.update {
                    it.copy(notifications = previous.notifications, unreadCount = previous.unreadCount)
                }
                _effect.trySend(NotificationEffect.ShowToast("Gagal menandai semua notifikasi"))
            }
        }
    }

    /** Optimistic with a restore: a row only hidden on screen would return on refresh and read as an ignored delete. */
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
        val pageGeneration = generation
        viewModelScope.launch {
            getNotifications(page = page, limit = PAGE_SIZE).collect { resource ->
                if (pageGeneration != generation) return@collect
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        if (page == 1) it.copy(isLoading = true) else it.copy(isLoadingMore = true, loadMoreError = null)
                    }

                    is Resource.Success -> {
                        val incoming = resource.data?.items.orEmpty()
                        loadedPages = page
                        _uiState.update { state ->
                            state.copy(
                                // Offset paging: a row added or removed between two loads shifts one onto
                                // the next page, and a repeated id crashes the keyed list (SG-435)
                                notifications =
                                    if (page == 1) incoming
                                    else (state.notifications + incoming).distinctBy { it.id },
                                unreadCount = resource.data?.unreadCount ?: state.unreadCount,
                                isLoading = false,
                                isLoadingMore = false,
                                loadMoreError = null,
                                pagesLanded = state.pagesLanded + 1,
                                isEndReached = incoming.size < PAGE_SIZE,
                                error = null,
                            )
                        }
                    }

                    // A later page answers on its own row with Coba lagi, so retrying it offline does not
                    // raise a toast each time.
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                error = if (page == 1) resource.message else it.error,
                                loadMoreError = if (page > 1) {
                                    resource.message?.takeIf { message -> message.isNotBlank() }
                                        ?: "Gagal memuat notifikasi"
                                } else {
                                    it.loadMoreError
                                },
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
