package com.android.core.notification.domain.repository

import com.android.core.common.Resource
import com.android.core.notification.domain.model.NotificationPage
import kotlinx.coroutines.flow.Flow

interface NotificationInboxRepository {

    /** One page of the bell, newest first, carrying the caller's unread total. */
    fun getNotifications(page: Int, limit: Int): Flow<Resource<NotificationPage>>

    /**
     * Marks one row read. Returns false on any failure — the caller is opening a screen either way
     * and a lost read flag must not cost the user that navigation.
     */
    suspend fun setRead(notificationId: String, read: Boolean): Boolean

    /** Marks the caller's whole inbox read. Returns false on failure, same reasoning. */
    suspend fun setAllRead(read: Boolean): Boolean

    /**
     * Deletes one row. Unlike the read flags this one is reported honestly to the caller: a row that
     * vanished from the list but not from the server would come back on the next refresh, so the UI
     * needs to know in order to put it back itself.
     */
    suspend fun delete(notificationId: String): Boolean

    /** Empties the inbox. Same contract as [delete]. */
    suspend fun deleteAll(): Boolean
}
