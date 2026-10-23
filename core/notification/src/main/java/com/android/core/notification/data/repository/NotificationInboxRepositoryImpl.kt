package com.android.core.notification.data.repository

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.notification.data.remote.NotificationInboxApiService
import com.android.core.notification.data.remote.dto.NotificationItemDto
import com.android.core.notification.data.remote.dto.SetReadRequest
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.model.NotificationPage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.domain.repository.NotificationInboxRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.HttpException
import java.io.IOException

class NotificationInboxRepositoryImpl(
    private val apiService: NotificationInboxApiService,
) : NotificationInboxRepository {

    override fun getNotifications(page: Int, limit: Int): Flow<Resource<NotificationPage>> = flow {
        emit(Resource.Loading())
        try {
            val response = apiService.getNotifications(page = page, limit = limit)
            if (!response.isSuccessful) {
                val raw = runCatching { response.errorBody()?.string() }.getOrNull()
                emit(Resource.Error(ApiErrorEnvelope.parse(raw).displayMessage(httpError(response.code()))))
                return@flow
            }
            val body = response.body()
            if (body == null) {
                emit(Resource.Error(EMPTY_RESPONSE))
                return@flow
            }
            if (body.success != true) {
                emit(Resource.Error(body.message ?: UNEXPECTED_ERROR))
                return@flow
            }
            emit(
                Resource.Success(
                    NotificationPage(
                        items = body.result.orEmpty().mapNotNull(::toDomain),
                        unreadCount = body.meta?.unreadCount ?: 0,
                    )
                )
            )
        } catch (e: IOException) {
            emit(Resource.Error(CONNECTION_ERROR))
        } catch (e: HttpException) {
            emit(Resource.Error(SERVER_ERROR))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: UNEXPECTED_ERROR))
        }
    }

    override suspend fun setRead(notificationId: String, read: Boolean): Boolean = runCatching {
        apiService.setRead(notificationId, SetReadRequest(read = read)).isSuccessful
    }.getOrElse { error ->
        Log.w(TAG, "Mark read failed for $notificationId", error)
        false
    }

    override suspend fun setAllRead(read: Boolean): Boolean = runCatching {
        apiService.setAllRead(SetReadRequest(read = read)).isSuccessful
    }.getOrElse { error ->
        Log.w(TAG, "Mark all read failed", error)
        false
    }

    override suspend fun delete(notificationId: String): Boolean = runCatching {
        val response = apiService.delete(notificationId)
        response.isSuccessful || response.code() == 404
    }.getOrElse { error ->
        Log.w(TAG, "Delete failed for $notificationId", error)
        false
    }

    override suspend fun deleteAll(): Boolean = runCatching {
        apiService.deleteAll().isSuccessful
    }.getOrElse { error ->
        Log.w(TAG, "Delete all failed", error)
        false
    }

    /**
     * Drops a row only without an id or entity; an unknown `type` survives as [PushNotificationType.UNKNOWN].
     * A holiday row survives a missing `entityId` too: the tap opens Kalender on today (SG-205).
     */
    private fun toDomain(dto: NotificationItemDto): AppNotification? {
        val id = dto.id ?: return null
        val type = PushNotificationType.from(dto.type)
        val entityId = dto.entityId ?: if (type.isHoliday) "" else return null
        return AppNotification(
            id = id,
            type = type,
            title = dto.title.orEmpty(),
            body = dto.body.orEmpty(),
            entityId = entityId,
            isRead = dto.readAt != null,
            createdAt = dto.createdAt.orEmpty(),
        )
    }

    private fun httpError(code: Int): String = when (code) {
        401 -> "Sesi telah berakhir, silakan masuk kembali"
        404 -> "Notifikasi tidak ditemukan"
        else -> "Gagal memuat notifikasi (HTTP $code)"
    }

    private companion object {
        const val TAG = "NotificationInbox"
        const val EMPTY_RESPONSE = "Respons kosong dari server"
        const val UNEXPECTED_ERROR = "Terjadi kesalahan yang tidak terduga"
        const val CONNECTION_ERROR = "Tidak dapat terhubung ke server"
        const val SERVER_ERROR = "Server sedang bermasalah"
    }
}
