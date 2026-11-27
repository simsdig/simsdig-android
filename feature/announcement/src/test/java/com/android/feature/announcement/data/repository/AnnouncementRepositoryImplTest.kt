package com.android.feature.announcement.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.feature.announcement.data.remote.AnnouncementApiService
import com.android.feature.announcement.data.remote.dto.AnnouncementDetailDto
import com.android.feature.announcement.data.remote.dto.AnnouncementDetailResponse
import com.android.feature.announcement.data.remote.dto.AnnouncementFeedResponse
import com.android.feature.announcement.data.remote.dto.AnnouncementItemDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncementRepositoryImplTest {

    private val api = mockk<AnnouncementApiService>()
    private val repository = AnnouncementRepositoryImpl(api)

    // ---- getAnnouncements ----

    @Test
    fun `the feed is loaded then delivered`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns Response.success(
            AnnouncementFeedResponse(
                success = true,
                result = listOf(
                    AnnouncementItemDto(id = "post-1", slug = "libur-idul-adha-2026", title = "Libur Idul Adha"),
                ),
            ),
        )

        val emissions = repository.getAnnouncements(page = 1, limit = 15).emissions()

        assertTrue("a reader must see the spinner before the cards", emissions.first() is Resource.Loading)
        val announcements = (emissions.last() as Resource.Success).data!!
        assertEquals(listOf("post-1"), announcements.map { it.id })
        assertEquals("libur-idul-adha-2026", announcements.single().slug)
    }

    /**
     * `GET api/posts/feed` takes Core's `FeedPostQuerySchema`, which defaults `limit` to 10 and —
     * unlike the shared pagination schema's 1000 — caps it at 50. Neither number is the app's 15, so
     * both halves of the window have to travel: a page that is not sent is page one forever, and a
     * size that is not sent is ten, quietly costing the eleventh announcement of every page.
     */
    @Test
    fun `the page and the page size reach the route exactly as asked`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns
            Response.success(AnnouncementFeedResponse(success = true, result = emptyList()))

        repository.getAnnouncements(page = 3, limit = 15).emissions()

        coVerify { api.getPosts(page = 3, limit = 15) }
    }

    @Test
    fun `a feed with no result is an empty list, not a failure`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns
            Response.success(AnnouncementFeedResponse(success = true, result = null))

        assertEquals(emptyList<Any>(), repository.getAnnouncements(1, 15).success())
    }

    // ---- the session-scoped cache ----

    /**
     * The feed is cached for three minutes, so scrolling back up a screen does not re-read a page
     * that has not changed. A cache hit is deliberately not preceded by [Resource.Loading]: the rows
     * are already on screen, and a spinner over them would be a flicker announcing nothing.
     */
    @Test
    fun `a page already read is served from memory instead of the network`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns Response.success(
            AnnouncementFeedResponse(success = true, result = listOf(AnnouncementItemDto(id = "post-1"))),
        )

        repository.getAnnouncements(1, 15).emissions()
        val second = repository.getAnnouncements(1, 15).emissions()

        coVerify(exactly = 1) { api.getPosts(any(), any()) }
        assertEquals(listOf("post-1"), (second.single() as Resource.Success).data!!.map { it.id })
    }

    /** Page and size are both in the cache key — page two must never be answered with page one. */
    @Test
    fun `a different page is a different entry`() = runTest {
        coEvery { api.getPosts(any(), any()) } answers {
            val page = firstArg<Int>()
            Response.success(AnnouncementFeedResponse(success = true, result = listOf(AnnouncementItemDto(id = "post-$page"))))
        }

        assertEquals(listOf("post-1"), repository.getAnnouncements(1, 15).success().map { it.id })
        assertEquals(listOf("post-2"), repository.getAnnouncements(2, 15).success().map { it.id })
        assertEquals(listOf("post-1"), repository.getAnnouncements(1, 15).success().map { it.id })

        coVerify(exactly = 2) { api.getPosts(any(), any()) }
    }

    /** Only a success is worth keeping; a refusal must not be replayed for the next three minutes. */
    @Test
    fun `a failed read is not cached, so a retry actually retries`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns errorResponse(code = 500, body = "<html>gateway</html>")
        repository.getAnnouncements(1, 15).error()

        coEvery { api.getPosts(any(), any()) } returns Response.success(
            AnnouncementFeedResponse(success = true, result = listOf(AnnouncementItemDto(id = "post-1"))),
        )

        assertEquals(listOf("post-1"), repository.getAnnouncements(1, 15).success().map { it.id })
        coVerify(exactly = 2) { api.getPosts(any(), any()) }
    }

    /** Pull-to-refresh is the reader asking for what was published since; the cache must not answer it. */
    @Test
    fun `a refresh asks the server even with the page cached`() = runTest {
        var version = 1
        coEvery { api.getPosts(any(), any()) } answers {
            Response.success(AnnouncementFeedResponse(success = true, result = listOf(AnnouncementItemDto(id = "post-v$version"))))
        }
        repository.getAnnouncements(1, 15).emissions()
        version = 2

        val refreshed = repository.getAnnouncements(1, 15, forceRefresh = true).emissions()

        assertTrue("a refresh shows its spinner like any read from the server", refreshed.first() is Resource.Loading)
        assertEquals(listOf("post-v2"), (refreshed.last() as Resource.Success).data!!.map { it.id })
        assertEquals(listOf("post-v2"), repository.getAnnouncements(1, 15).success().map { it.id })
        coVerify(exactly = 2) { api.getPosts(any(), any()) }
    }

    /**
     * A new post on top pushes the last post of page one onto page two, so a page two kept from
     * before the refresh would never show it. The refresh drops every page, Beranda's short one too.
     */
    @Test
    fun `a refresh drops the later pages too`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns Response.success(
            AnnouncementFeedResponse(success = true, result = listOf(AnnouncementItemDto(id = "post-1"))),
        )
        repository.getAnnouncements(1, 15).emissions()
        repository.getAnnouncements(2, 15).emissions()
        repository.getAnnouncements(1, 5).emissions()

        repository.getAnnouncements(1, 15, forceRefresh = true).emissions()
        repository.getAnnouncements(2, 15).emissions()
        repository.getAnnouncements(1, 5).emissions()

        coVerify(exactly = 2) { api.getPosts(page = 2, limit = 15) }
        coVerify(exactly = 2) { api.getPosts(page = 1, limit = 5) }
    }

    // ---- getAnnouncementBySlug ----

    @Test
    fun `a detail is fetched by the slug it was given`() = runTest {
        coEvery { api.getPostBySlug(any()) } returns Response.success(
            AnnouncementDetailResponse(
                success = true,
                result = AnnouncementDetailDto(
                    id = "post-1",
                    slug = "libur-idul-adha-2026",
                    title = "Libur Idul Adha",
                    contentHtml = "<p>Diliburkan.</p>",
                ),
            ),
        )

        val detail = repository.getAnnouncementBySlug("libur-idul-adha-2026").success()

        assertEquals("Libur Idul Adha", detail.title)
        assertEquals("<p>Diliburkan.</p>", detail.contentHtml)
        coVerify { api.getPostBySlug("libur-idul-adha-2026") }
    }

    /** The detail is not cached — an article edited on the web must read as edited on the phone. */
    @Test
    fun `opening the same article twice reads it twice`() = runTest {
        coEvery { api.getPostBySlug(any()) } returns
            Response.success(AnnouncementDetailResponse(success = true, result = AnnouncementDetailDto(id = "post-1")))

        repository.getAnnouncementBySlug("libur-idul-adha-2026").emissions()
        repository.getAnnouncementBySlug("libur-idul-adha-2026").emissions()

        coVerify(exactly = 2) { api.getPostBySlug("libur-idul-adha-2026") }
    }

    @Test
    fun `a detail response with no result is reported rather than shown blank`() = runTest {
        coEvery { api.getPostBySlug(any()) } returns
            Response.success(AnnouncementDetailResponse(success = true, result = null))

        assertEquals("Gagal memproses data", repository.getAnnouncementBySlug("libur").error().message)
    }

    // ---- getAnnouncementById ----

    @Test
    fun `a detail is fetched by the post id it was given`() = runTest {
        coEvery { api.getPostById(any()) } returns Response.success(
            AnnouncementDetailResponse(
                success = true,
                result = AnnouncementDetailDto(
                    id = "post-1",
                    slug = "libur-idul-adha-2026",
                    title = "Libur Idul Adha",
                    contentHtml = "<p>Libur</p>",
                ),
            ),
        )

        val detail = repository.getAnnouncementById("post-1").success()

        assertEquals("post-1", detail.id)
        assertEquals("Libur Idul Adha", detail.title)
        coVerify { api.getPostById("post-1") }
        coVerify(exactly = 0) { api.getPostBySlug(any()) }
    }

    @Test
    fun `a 404 without Core's envelope is an ordinary error, not a missing post`() = runTest {
        listOf("", "<html>Not Found</html>").forEach { body ->
            coEvery { api.getPostById(any()) } returns errorResponse(code = 404, body = body)

            val error = repository.getAnnouncementById("post-1").error()

            assertNull(error.code)
            assertFalse(AnnouncementErrors.isNotFound(error.code))
            assertEquals("Terjadi kesalahan: 404", error.message)
        }
    }

    @Test
    fun `the 404 Core sends for a missing post is the not-found code`() = runTest {
        coEvery { api.getPostById(any()) } returns errorResponse(
            code = 404,
            body = envelope(code = "E-240003", field = "_root", message = "Konten tidak ditemukan"),
        )

        val error = repository.getAnnouncementById("post-1").error()

        assertEquals("E-240003", error.code)
        assertTrue(AnnouncementErrors.isNotFound(error.code))
        assertEquals(ApiError.withCode("Konten tidak ditemukan", "E-240003"), error.message)
    }

    @Test
    fun `Core's generic record-not-found also means the post is gone`() = runTest {
        coEvery { api.getPostById(any()) } returns errorResponse(
            code = 404,
            body = envelope(code = "E-100011", field = "_root", message = "Data tidak ditemukan"),
        )

        val error = repository.getAnnouncementById("post-1").error()

        assertEquals("E-100011", error.code)
        assertTrue(AnnouncementErrors.isNotFound(error.code))
    }

    @Test
    fun `a slug that is gone carries Core's code too`() = runTest {
        coEvery { api.getPostBySlug(any()) } returns errorResponse(
            code = 404,
            body = envelope(code = "CR-240003", field = "_root", message = "Konten tidak ditemukan"),
        )

        assertTrue(AnnouncementErrors.isNotFound(repository.getAnnouncementBySlug("sudah-dihapus").error().code))
    }

    @Test
    fun `another refusal is not a missing post`() = runTest {
        coEvery { api.getPostById(any()) } returns errorResponse(
            code = 400,
            body = envelope(code = "E-100001", field = "postId", message = "Id tidak valid"),
        )

        assertFalse(AnnouncementErrors.isNotFound(repository.getAnnouncementById("bad").error().code))
    }

    @Test
    fun `a failure without an envelope carries no code`() = runTest {
        coEvery { api.getPostById(any()) } returns errorResponse(code = 502, body = "<html>gateway</html>")

        assertNull(repository.getAnnouncementById("post-1").error().code)
    }

    // ---- failures ----

    @Test
    fun `a refusal reaches the reader as Core's own copy, code attached`() = runTest {
        coEvery { api.getPostBySlug(any()) } returns errorResponse(
            code = 404,
            body = envelope(code = "E-240003", field = "_root", message = "Konten tidak ditemukan"),
        )

        val error = repository.getAnnouncementBySlug("sudah-dihapus").error()

        assertEquals(ApiError.withCode("Konten tidak ditemukan", "E-240003"), error.message)
    }

    /**
     * The same refusal on the other side of Core's `CR-` → `E-` rename. The code travels verbatim
     * either way, and still names one registry entry rather than a shape of refusal.
     */
    @Test
    fun `a legacy prefixed code survives to the reader and still matches its new spelling`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns errorResponse(
            code = 401,
            body = envelope(code = "CR-100003", field = "_root", message = "Unable to authenticate you."),
        )

        val error = repository.getAnnouncements(1, 15).error()

        assertEquals(ApiError.withCode("Unable to authenticate you.", "CR-100003"), error.message)
        assertTrue(
            "both prefixes name the same registry entry",
            ApiErrorCode.matches("CR-100003", "E-100003"),
        )
    }

    @Test
    fun `an envelope with no errors array still yields its top-level message`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns errorResponse(
            code = 422,
            body = """{ "success": false, "message": "Unprocessable Entity" }""",
        )

        assertEquals("Unprocessable Entity", repository.getAnnouncements(1, 15).error().message)
    }

    @Test
    fun `a refusal the server did not explain falls back to the status`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns errorResponse(code = 502, body = "<html>gateway</html>")

        assertEquals("Terjadi kesalahan: 502", repository.getAnnouncements(1, 15).error().message)
    }

    /**
     * A 200 that says `success: false` is Core disagreeing with its own status line. The envelope's
     * message is the only account of what happened, so it is what the reader gets.
     */
    @Test
    fun `a 200 the server itself calls a failure is one`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns Response.success(
            AnnouncementFeedResponse(success = false, message = "Gagal memuat pengumuman", result = emptyList()),
        )
        assertEquals("Gagal memuat pengumuman", repository.getAnnouncements(1, 15).error().message)

        coEvery { api.getPostBySlug(any()) } returns Response.success(
            AnnouncementDetailResponse(success = false, message = "Konten tidak ditemukan"),
        )
        assertEquals("Konten tidak ditemukan", repository.getAnnouncementBySlug("libur").error().message)
    }

    @Test
    fun `a 200 that calls itself a failure and says nothing else still says something`() = runTest {
        coEvery { api.getPostBySlug(any()) } returns
            Response.success(AnnouncementDetailResponse(success = false, message = null))
        assertEquals("Terjadi kesalahan tidak terduga", repository.getAnnouncementBySlug("libur").error().message)

        coEvery { api.getPosts(any(), any()) } returns
            Response.success(AnnouncementFeedResponse(success = false, message = null))
        assertEquals("Terjadi kesalahan tidak terduga", repository.getAnnouncements(1, 15).error().message)
    }

    @Test
    fun `a 200 with no body at all is not an empty feed`() = runTest {
        coEvery { api.getPosts(any(), any()) } returns Response.success<AnnouncementFeedResponse>(null)

        assertEquals("Data tidak ditemukan", repository.getAnnouncements(1, 15).error().message)
    }

    @Test
    fun `a dropped connection is reported as one`() = runTest {
        coEvery { api.getPosts(any(), any()) } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.getAnnouncements(1, 15).error().message)
    }

    @Test
    fun `a thrown HTTP failure is reported as a server error`() = runTest {
        coEvery { api.getPosts(any(), any()) } throws HttpException(errorResponse<Unit>(code = 503, body = "unavailable"))

        assertEquals("Terjadi kesalahan server", repository.getAnnouncements(1, 15).error().message)
    }

    @Test
    fun `anything else thrown still says something`() = runTest {
        coEvery { api.getPosts(any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.getAnnouncements(1, 15).error().message)

        // A crash with nothing to say still has to reach the screen as a sentence.
        coEvery { api.getPosts(any(), any()) } throws NullPointerException()
        assertEquals("Terjadi kesalahan tidak terduga", repository.getAnnouncements(1, 15).error().message)
    }

    @Test
    fun `the detail route reports the same three failures the feed does`() = runTest {
        coEvery { api.getPostBySlug(any()) } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.getAnnouncementBySlug("libur").error().message)

        coEvery { api.getPostBySlug(any()) } throws HttpException(errorResponse<Unit>(code = 503, body = "unavailable"))
        assertEquals("Terjadi kesalahan server", repository.getAnnouncementBySlug("libur").error().message)

        coEvery { api.getPostBySlug(any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.getAnnouncementBySlug("libur").error().message)

        coEvery { api.getPostBySlug(any()) } returns Response.success<AnnouncementDetailResponse>(null)
        assertEquals("Data tidak ditemukan", repository.getAnnouncementBySlug("libur").error().message)
    }

    // ---- helpers ----

    private suspend fun <T> Flow<Resource<T>>.emissions(): List<Resource<T>> = toList()

    private suspend fun <T> Flow<Resource<T>>.success(): T = (emissions().last() as Resource.Success).data!!

    private suspend fun <T> Flow<Resource<T>>.error(): Resource.Error<T> = emissions().last() as Resource.Error<T>

    private fun <T> errorResponse(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun envelope(code: String, field: String, message: String) = """
        { "success": false, "message": "Request failed",
          "errors": [ { "code": "$code", "field": "$field", "message": "$message" } ] }
    """.trimIndent()
}
