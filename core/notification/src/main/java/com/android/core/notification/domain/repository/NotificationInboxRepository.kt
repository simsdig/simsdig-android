package com.android.core.notification.domain.repository

import com.android.core.common.Resource
import com.android.core.notification.domain.model.NotificationPage
import kotlinx.coroutines.flow.Flow

interface NotificationInboxRepository {

    fun getNotifications(page: Int, limit: Int): Flow<Resource<NotificationPage>>

    /** Marks one row read. Returns false on any failure; a lost read flag must not cost the user the navigation. */
    suspend fun setRead(notificationId: String, read: Boolean): Boolean

    suspend fun setAllRead(read: Boolean): Boolean

    /** Deletes one row. Reported honestly: a row gone from the list but not the server returns on refresh, so the UI must restore it. */
    suspend fun delete(notificationId: String): Boolean

    suspend fun deleteAll(): Boolean
}
