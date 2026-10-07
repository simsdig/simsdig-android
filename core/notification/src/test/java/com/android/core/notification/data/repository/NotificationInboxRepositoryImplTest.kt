package com.android.core.notification.data.repository

import com.android.core.common.Resource
import com.android.core.notification.data.remote.NotificationInboxApiService
import com.android.core.notification.data.remote.dto.NotificationListResponse
import com.android.core.notification.data.remote.dto.NotificationMetaDto
import com.android.core.notification.data.remote.dto.SetReadRequest
import com.android.core.notification.domain.model.NotificationPage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.errorResponse
import com.android.core.notification.inboxResponse
import com.android.core.notification.notificationDto
import com.android.core.notification.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response as OkHttpResponse
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

/**
 * The bell, which is the one list in this app with no cache behind it: it exists to answer "is there
 * anything new", and a cache would let it keep answering with what was true minutes ago.
 *
 * Two asymmetries carry most of this. **404 means opposite things on two routes** — `delete` counts
 * a row that is already gone as the outcome the caller asked for, while `setRead` returns
 * `isSuccessful` alone and reports the same vanished row as a failure. And **the local Indonesian
 * copy is a fallback, not the message**: `httpError(code)` is only what
 * `ApiErrorEnvelope.displayMessage` falls back to, so a refusal the server explained reaches the
 * reader in the server's own words with its registry code attached.
 *
 * The badge is never derived from the page. `unreadCount = body.meta?.unreadCount ?: 0`, so a
 * response whose `meta` block never arrived zeroes the bell even when every row on the page is
 * unread — pinned here as it stands, so changing it later is a decision rather than an accident.
 * Same for `isOffline`/`isUnauthorized`, which this repository never sets, unlike
 * `:feature:attendance`.
 */
class NotificationInboxRepositoryImplTest {

    private val api = mockk<NotificationInboxApiService>()
    private val repository = NotificationInboxRepositoryImpl(api)

    /** Every failure path below logs, and `android.util.Log` throws on the JVM test classpath. */
    @Before
    fun setUp() {
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private suspend fun read(page: Int = 1, limit: Int = 20): List<Resource<NotificationPage>> =
        repository.getNotifications(page = page, limit = limit).toList()

    /** Every read announces itself first, success or failure — the bell has a spinner either way. */
    private fun List<Resource<NotificationPage>>.page(): NotificationPage {
        assertEquals("a read emits exactly Loading then its outcome", 2, size)
        assertTrue(first() is Resource.Loading)
        return (last() as Resource.Success).data!!
    }

    private fun List<Resource<NotificationPage>>.failure(): Resource.Error<NotificationPage> {
        assertEquals("a read emits exactly Loading then its outcome", 2, size)
        assertTrue(first() is Resource.Loading)
        return last() as Resource.Error<NotificationPage>
    }

    // ---- what was asked for ----

    /**
     * `page` and `limit` are always sent explicitly because every Core list route defaults to ten
     * rows (AND-84) — an omitted limit truncates the bell at ten and the badge disagrees with the
     * list. `unread` is left null on purpose so read rows still show.
     */
    @Test
    fun `the page and limit the caller asked for are the ones that travel, with unread left open`() =
        runTest {
            coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse()

            read(page = 3, limit = 50).page()

            val page = slot<Int>()
            val limit = slot<Int>()
            coVerify(exactly = 1) { api.getNotifications(capture(page), capture(limit), isNull()) }
            assertEquals(3, page.captured)
            assertEquals(50, limit.captured)
        }

    /**
     * The same two, one layer lower: Kotlin default arguments on a Retrofit interface reach the wire
     * through a synthetic bridge, so "the repository passed them" and "they are in the query string"
     * are two different claims. `unread` must be absent from the URL, not `unread=null`.
     */
    @Test
    fun `page and limit reach the query string and unread does not appear at all`() = runTest {
        val capture = CapturingInterceptor()
        val service = Retrofit.Builder()
            .baseUrl("https://example.test/")
            .client(OkHttpClient.Builder().addInterceptor(capture).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NotificationInboxApiService::class.java)

        service.getNotifications(page = 2, limit = 50)

        val request = requireNotNull(capture.request)
        assertEquals("GET", request.method)
        assertEquals("https://example.test/api/notifications?page=2&limit=50", request.url.toString())
        assertNull(request.url.queryParameter("unread"))
    }

    // ---- what came back ----

    @Test
    fun `a page arrives as Loading then Success`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse()

        val emissions = read()

        assertTrue(emissions[0] is Resource.Loading)
        assertTrue(emissions[1] is Resource.Success)
        assertEquals(listOf("notif-1"), emissions.page().items.map { it.id })
    }

    @Test
    fun `the badge is the caller's whole unread total, read from meta`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(notificationDto(id = "a"), notificationDto(id = "b")),
            meta = NotificationMetaDto(page = 1, limit = 20, unreadCount = 41),
        )

        assertEquals(41, read().page().unreadCount)
    }

    /**
     * A response with no `meta` block zeroes the bell even though every row on the page is unread.
     * That is the code as it stands, and the badge is the only thing that would show it — worth
     * pinning so a server change that drops `meta` is caught here rather than by a reader.
     */
    @Test
    fun `a page with no meta block zeroes the badge, however unread the page is`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(notificationDto(id = "a", readAt = null), notificationDto(id = "b", readAt = null)),
            meta = null,
        )

        val page = read().page()

        assertEquals(0, page.unreadCount)
        assertEquals(listOf(false, false), page.items.map { it.isRead })
    }

    @Test
    fun `a meta block that omits unreadCount does the same`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            meta = NotificationMetaDto(page = 1, limit = 20, unreadCount = null),
        )

        assertEquals(0, read().page().unreadCount)
    }

    @Test
    fun `an empty inbox is a success with nothing in it, not an error`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = emptyList(),
            meta = NotificationMetaDto(unreadCount = 0),
        )

        val page = read().page()

        assertEquals(emptyList<String>(), page.items.map { it.id })
        assertEquals(0, page.unreadCount)
    }

    /** `result` absent is not the same wire shape as `result: []`, and must not be a crash either. */
    @Test
    fun `a page with no result array at all is an empty page`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns Response.success(
            NotificationListResponse(result = null, meta = NotificationMetaDto(unreadCount = 3), success = true),
        )

        val page = read().page()

        assertEquals(emptyList<String>(), page.items.map { it.id })
        assertEquals(3, page.unreadCount)
    }

    // ---- which rows survive the mapping ----

    /**
     * A row is dropped only when it has nothing to be or nowhere to go. Everything else survives,
     * including a `type` this build has never heard of: it becomes an unopenable row rather than a
     * row that silently disappeared, which is the same posture the push path takes.
     */
    @Test
    fun `only a row with no id or no entityId is dropped`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(
                notificationDto(id = "keep-1"),
                notificationDto(id = null),
                notificationDto(id = "keep-2", entityId = null),
                notificationDto(id = "keep-3", type = "POST_PUBLISHED"),
                notificationDto(id = "keep-4", type = null),
                notificationDto(id = "keep-5", title = null, body = null, createdAt = null),
            ),
        )

        val items = read().page().items

        assertEquals(listOf("keep-1", "keep-3", "keep-4", "keep-5"), items.map { it.id })
        assertEquals(PushNotificationType.UNKNOWN, items[1].type)
        assertEquals(PushNotificationType.UNKNOWN, items[2].type)
        assertEquals("", items[3].title)
        assertEquals("", items[3].body)
        assertEquals("", items[3].createdAt)
    }

    /** SG-205: a holiday row's entity is a date, and with none its tap opens Kalender on today. */
    @Test
    fun `a holiday row with no entityId is kept, with an empty date`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(
                notificationDto(id = "holiday-1", type = "HOLIDAY_ANNOUNCED", entityId = "2026-12-25"),
                notificationDto(id = "holiday-2", type = "HOLIDAY_CHANGED", entityId = null),
                notificationDto(id = "holiday-3", type = "HOLIDAY_CANCELLED", entityId = null),
            ),
        )

        val items = read().page().items

        assertEquals(listOf("holiday-1", "holiday-2", "holiday-3"), items.map { it.id })
        assertEquals(
            listOf(
                PushNotificationType.HOLIDAY_ANNOUNCED,
                PushNotificationType.HOLIDAY_CHANGED,
                PushNotificationType.HOLIDAY_CANCELLED,
            ),
            items.map { it.type },
        )
        assertEquals(listOf("2026-12-25", "", ""), items.map { it.entityId })
    }

    /**
     * An id that is present but empty is kept: only `null` drops a row. Blank ids are the server's
     * problem, and inventing a stricter rule here would hide rows the bell's own badge counted.
     */
    @Test
    fun `a blank id is kept, because the rule is null and not blank`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(notificationDto(id = "", entityId = "")),
        )

        assertEquals(1, read().page().items.size)
    }

    @Test
    fun `isRead is readAt having happened, not a flag of its own`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(
                notificationDto(id = "unread", readAt = null),
                notificationDto(id = "read", readAt = "2026-08-27T02:00:00.000Z"),
            ),
        )

        assertEquals(listOf(false, true), read().page().items.map { it.isRead })
    }

    @Test
    fun `every other field travels through unchanged`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(
            items = listOf(
                notificationDto(
                    id = "notif-9",
                    type = "EXAM_GRADED",
                    title = "Nilai ujian keluar",
                    body = "Nilai Ujian Tengah Semester sudah dapat dilihat.",
                    entityId = "attempt-3",
                    createdAt = "2026-08-27T01:00:00.000Z",
                ),
            ),
        )

        val row = read().page().items.single()

        assertEquals("notif-9", row.id)
        assertEquals(PushNotificationType.EXAM_GRADED, row.type)
        assertEquals("Nilai ujian keluar", row.title)
        assertEquals("Nilai Ujian Tengah Semester sudah dapat dilihat.", row.body)
        assertEquals("attempt-3", row.entityId)
        assertEquals("2026-08-27T01:00:00.000Z", row.createdAt)
    }

    // ---- how a failed read is explained ----

    /**
     * The server's own copy wins over the local fallback, with its registry code appended so a
     * screenshot names one specific refusal (AND-95). A test asserting "Sesi telah berakhir…"
     * against a body that carries an envelope would be asserting the wrong half.
     */
    @Test
    fun `a refusal reaches the reader in the server's words, not in ours`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns errorResponse(
            code = 401,
            body = """
                { "success": false, "message": "Request failed",
                  "errors": [ { "code": "E-100003", "field": "_root", "message": "Unable to authenticate you." } ] }
            """.trimIndent(),
        )

        assertEquals("Unable to authenticate you. (E-100003)", read().failure().message)
    }

    @Test
    fun `an envelope with only a message and no errors array still beats the fallback`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns errorResponse(
            code = 403,
            body = """{ "success": false, "message": "Anda tidak berhak membaca notifikasi ini" }""",
        )

        assertEquals("Anda tidak berhak membaca notifikasi ini", read().failure().message)
    }

    /**
     * The local copy is what is left when the server said nothing usable — an empty body, or an HTML
     * page from a proxy that never reached Core at all.
     */
    @Test
    fun `a refusal the server did not explain falls back to the local copy, per status`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns errorResponse(401)
        assertEquals("Sesi telah berakhir, silakan masuk kembali", read().failure().message)

        coEvery { api.getNotifications(any(), any(), any()) } returns
            errorResponse(404, "<html><body>Not Found</body></html>")
        assertEquals("Notifikasi tidak ditemukan", read().failure().message)

        coEvery { api.getNotifications(any(), any(), any()) } returns errorResponse(500, "boom")
        assertEquals("Gagal memuat notifikasi (HTTP 500)", read().failure().message)
    }

    /** A 200 the server itself calls a failure is one, and its own sentence is what to show. */
    @Test
    fun `a 200 that says success false is an error carrying the body's message`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns
            inboxResponse(success = false, message = "Gagal memuat notifikasi")
        assertEquals("Gagal memuat notifikasi", read().failure().message)

        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(success = false, message = null)
        assertEquals("Terjadi kesalahan yang tidak terduga", read().failure().message)

        coEvery { api.getNotifications(any(), any(), any()) } returns inboxResponse(success = null)
        assertEquals("Terjadi kesalahan yang tidak terduga", read().failure().message)
    }

    @Test
    fun `a 200 with no body at all is not an empty inbox`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } returns
            Response.success<NotificationListResponse>(null)

        assertEquals("Respons kosong dari server", read().failure().message)
    }

    @Test
    fun `a dropped connection is reported as one`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } throws IOException("unreachable")

        assertEquals("Tidak dapat terhubung ke server", read().failure().message)
    }

    @Test
    fun `a thrown HTTP failure is reported as a server problem`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))

        assertEquals("Server sedang bermasalah", read().failure().message)
    }

    @Test
    fun `anything else thrown still says something`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", read().failure().message)

        coEvery { api.getNotifications(any(), any(), any()) } throws NullPointerException()
        assertEquals("Terjadi kesalahan yang tidak terduga", read().failure().message)
    }

    /**
     * Unlike `:feature:attendance`, nothing here sets either flag: a dropped connection is not
     * marked offline and a dead session is not marked unauthorized, so no caller of the bell can
     * queue a retry or bounce to login off this repository. Pinned as it stands.
     */
    @Test
    fun `no inbox failure claims to be offline or unauthorized`() = runTest {
        coEvery { api.getNotifications(any(), any(), any()) } throws IOException("unreachable")
        read().failure().let {
            assertFalse(it.isOffline)
            assertFalse(it.isUnauthorized)
        }

        coEvery { api.getNotifications(any(), any(), any()) } returns errorResponse(
            code = 401,
            body = """{ "errors": [ { "code": "E-100003", "field": "_root", "message": "Unable to authenticate you." } ] }""",
        )
        read().failure().let {
            assertFalse(it.isOffline)
            assertFalse("even the session-dead code does not raise it", it.isUnauthorized)
        }
    }

    // ---- the four mutations ----

    @Test
    fun `setRead reports exactly what the status line said`() = runTest {
        val body = slot<SetReadRequest>()
        coEvery { api.setRead(any(), capture(body)) } returns Response.success(Unit)
        assertTrue(repository.setRead("notif-1", read = true))
        assertTrue(body.captured.read)

        coEvery { api.setRead(any(), capture(body)) } returns Response.success(Unit)
        assertTrue(repository.setRead("notif-1", read = false))
        assertFalse("false un-reads, which is why the body is a flag and not an empty POST", body.captured.read)
    }

    /**
     * The other half of the 404 asymmetry: marking a row that is already gone as read reports
     * failure, while deleting that same row reports success.
     */
    @Test
    fun `setRead on a row that is gone reports failure`() = runTest {
        coEvery { api.setRead(any(), any()) } returns errorResponse(404)

        assertFalse(repository.setRead("notif-1", read = true))
    }

    @Test
    fun `setAllRead reports the status line and carries the flag`() = runTest {
        val body = slot<SetReadRequest>()
        coEvery { api.setAllRead(capture(body)) } returns Response.success(Unit)
        assertTrue(repository.setAllRead(read = true))
        assertTrue(body.captured.read)

        coEvery { api.setAllRead(any()) } returns errorResponse(500)
        assertFalse(repository.setAllRead(read = true))
    }

    /** A row that is already gone is the outcome the caller asked for, not a failure. */
    @Test
    fun `delete counts a 404 as success and anything else as the failure it is`() = runTest {
        coEvery { api.delete(any()) } returns Response.success(Unit)
        assertTrue(repository.delete("notif-1"))

        coEvery { api.delete(any()) } returns errorResponse(404)
        assertTrue("the row is gone, which is what was asked", repository.delete("notif-1"))

        coEvery { api.delete(any()) } returns errorResponse(403)
        assertFalse(repository.delete("notif-1"))

        coEvery { api.delete(any()) } returns errorResponse(500)
        assertFalse(repository.delete("notif-1"))
    }

    /**
     * `deleteAll` does not share the 404 forgiveness: emptying an inbox is never answered with one
     * server-side, so a 404 there means the route moved, not that the work was already done.
     */
    @Test
    fun `deleteAll does not forgive a 404`() = runTest {
        coEvery { api.deleteAll() } returns Response.success(Unit)
        assertTrue(repository.deleteAll())

        coEvery { api.deleteAll() } returns errorResponse(404)
        assertFalse(repository.deleteAll())
    }

    /**
     * None of the four may throw. Each is called from a screen that has already moved on — a row
     * animating away, a screen being opened — and an exception here would take that with it.
     */
    @Test
    fun `no mutation throws, whatever the call does`() = runTest {
        coEvery { api.setRead(any(), any()) } throws IOException("unreachable")
        coEvery { api.setAllRead(any()) } throws IllegalStateException("gson blew up")
        coEvery { api.delete(any()) } throws IOException("unreachable")
        coEvery { api.deleteAll() } throws HttpException(errorResponse<Unit>(500, "boom"))

        assertFalse(repository.setRead("notif-1", read = true))
        assertFalse(repository.setAllRead(read = true))
        assertFalse(repository.delete("notif-1"))
        assertFalse(repository.deleteAll())
    }

    @Test
    fun `the id the caller named is the one on the wire`() = runTest {
        coEvery { api.setRead(any(), any()) } returns Response.success(Unit)
        coEvery { api.delete(any()) } returns Response.success(Unit)

        repository.setRead("notif-42", read = true)
        repository.delete("notif-43")

        coVerify(exactly = 1) { api.setRead("notif-42", any()) }
        coVerify(exactly = 1) { api.delete("notif-43") }
    }

    /** Captures the outbound request and short-circuits with an empty envelope — no server needed. */
    private class CapturingInterceptor : Interceptor {
        var request: Request? = null

        override fun intercept(chain: Interceptor.Chain): OkHttpResponse {
            val captured = chain.request()
            request = captured
            return OkHttpResponse.Builder()
                .request(captured)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"success":true,"result":[]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }
}
