package com.android.core.notification

import android.util.Log
import com.android.core.notification.data.remote.dto.NotificationItemDto
import com.android.core.notification.data.remote.dto.NotificationListResponse
import com.android.core.notification.data.remote.dto.NotificationMetaDto
import com.android.core.notification.domain.model.AppNotification
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.push.PushPayload
import io.mockk.every
import io.mockk.mockkStatic
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/**
 * Fixtures shared by this module's tests. Not a test itself.
 *
 * Every factory defaults to one plausible letter-approval event — the same event in all four shapes
 * it exists in (`data` map, inbox DTO, [AppNotification], [PushMessage]) — because half of what is
 * asserted here is that those four shapes agree with each other.
 */

/**
 * `android.util.Log` is a throwing stub on the JVM unit-test classpath, and this module logs on
 * every failure path there is: both token calls, all four inbox mutations, the presenter's
 * permission guard and the Firebase lookup. Without this a test fails at the diagnostic rather than
 * at the assertion.
 *
 * `isLoggable`/`println`/`getStackTraceString` are stubbed as well even though nothing in this
 * module calls them: `mockkStatic` routes **every** static on the class through the mock, and the
 * Firebase SDK reached in `FcmPushTokenLifecycleTest` logs from inside its own initialiser.
 */
fun silenceAndroidLog() {
    mockkStatic(Log::class)
    every { Log.v(any(), any<String>()) } returns 0
    every { Log.d(any(), any<String>()) } returns 0
    every { Log.i(any(), any<String>()) } returns 0
    every { Log.w(any(), any<String>()) } returns 0
    every { Log.e(any(), any<String>()) } returns 0
    every { Log.v(any(), any<String>(), any()) } returns 0
    every { Log.d(any(), any<String>(), any()) } returns 0
    every { Log.i(any(), any<String>(), any()) } returns 0
    every { Log.w(any(), any<String>(), any()) } returns 0
    every { Log.e(any(), any<String>(), any()) } returns 0
    every { Log.w(any(), any<Throwable>()) } returns 0
    every { Log.isLoggable(any(), any()) } returns false
    every { Log.getStackTraceString(any()) } returns ""
    every { Log.println(any(), any(), any()) } returns 0
}

/** The `data` block of one Core push, exactly as FCM hands it over — six string keys, no more. */
fun pushData(
    notificationId: String = "notif-1",
    type: String = "LETTER_APPROVED",
    entityId: String = "letter-1",
    title: String = "Surat disetujui",
    body: String = "Pengajuan surat \"Izin\" telah disetujui.",
): Map<String, String> = mapOf(
    PushPayload.KEY_NOTIFICATION_ID to notificationId,
    PushPayload.KEY_TYPE to type,
    PushPayload.KEY_ENTITY_ID to entityId,
    PushPayload.KEY_TITLE to title,
    PushPayload.KEY_BODY to body,
)

fun pushMessage(
    notificationId: String = "notif-1",
    type: PushNotificationType = PushNotificationType.LETTER_APPROVED,
    entityId: String = "letter-1",
    title: String = "Surat disetujui",
    body: String = "Pengajuan surat \"Izin\" telah disetujui.",
) = PushMessage(
    notificationId = notificationId,
    type = type,
    entityId = entityId,
    title = title,
    body = body,
)

/** The same event as an inbox row. [isRead] is `readAt != null` server-side, so it is spelled that way. */
fun appNotification(
    id: String = "notif-1",
    type: PushNotificationType = PushNotificationType.LETTER_APPROVED,
    title: String = "Surat disetujui",
    body: String = "Pengajuan surat \"Izin\" telah disetujui.",
    entityId: String = "letter-1",
    isRead: Boolean = false,
    createdAt: String = "2026-08-27T01:00:00.000Z",
) = AppNotification(
    id = id,
    type = type,
    title = title,
    body = body,
    entityId = entityId,
    isRead = isRead,
    createdAt = createdAt,
)

/** One row of `GET api/notifications`. Every field is nullable on the wire, so every one is here. */
fun notificationDto(
    id: String? = "notif-1",
    type: String? = "LETTER_APPROVED",
    title: String? = "Surat disetujui",
    body: String? = "Pengajuan surat \"Izin\" telah disetujui.",
    entityId: String? = "letter-1",
    readAt: String? = null,
    createdAt: String? = "2026-08-27T01:00:00.000Z",
) = NotificationItemDto(
    id = id,
    type = type,
    title = title,
    body = body,
    entityId = entityId,
    readAt = readAt,
    createdAt = createdAt,
)

/**
 * A 200 page. [meta] is deliberately an explicit parameter rather than always-present: a response
 * whose `meta` block never arrived is the case that zeroes the bell, and it has to be expressible.
 */
fun inboxResponse(
    items: List<NotificationItemDto> = listOf(notificationDto()),
    meta: NotificationMetaDto? = NotificationMetaDto(page = 1, limit = 20, unreadCount = 7),
    success: Boolean? = true,
    message: String? = null,
): Response<NotificationListResponse> = Response.success(
    NotificationListResponse(result = items, meta = meta, success = success, message = message),
)

/** A non-2xx carrying whatever the server actually sent — an envelope, an HTML proxy page, nothing. */
fun <T> errorResponse(code: Int, body: String = ""): Response<T> =
    Response.error(code, body.toResponseBody("application/json".toMediaType()))
