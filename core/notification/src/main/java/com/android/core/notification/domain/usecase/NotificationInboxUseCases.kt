package com.android.core.notification.domain.usecase

import com.android.core.common.Resource
import com.android.core.notification.domain.model.NotificationPage
import com.android.core.notification.domain.repository.NotificationInboxRepository
import kotlinx.coroutines.flow.Flow

/**
 * `page`/`limit` are always sent explicitly: every list route on Core defaults to 10 rows, so an
 * omitted limit silently truncates the bell at ten (AND-84).
 */
class GetNotificationsUseCase(
    private val repository: NotificationInboxRepository,
) {
    operator fun invoke(page: Int, limit: Int): Flow<Resource<NotificationPage>> =
        repository.getNotifications(page = page, limit = limit)
}

class MarkNotificationReadUseCase(
    private val repository: NotificationInboxRepository,
) {
    suspend operator fun invoke(notificationId: String, read: Boolean = true): Boolean =
        repository.setRead(notificationId = notificationId, read = read)
}

class MarkAllNotificationsReadUseCase(
    private val repository: NotificationInboxRepository,
) {
    suspend operator fun invoke(read: Boolean = true): Boolean = repository.setAllRead(read = read)
}

class DeleteNotificationUseCase(
    private val repository: NotificationInboxRepository,
) {
    suspend operator fun invoke(notificationId: String): Boolean = repository.delete(notificationId)
}

class ClearNotificationsUseCase(
    private val repository: NotificationInboxRepository,
) {
    suspend operator fun invoke(): Boolean = repository.deleteAll()
}
