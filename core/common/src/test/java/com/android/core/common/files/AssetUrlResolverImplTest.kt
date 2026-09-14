package com.android.core.common.files

import com.android.core.common.Resource
import com.android.core.common.files.remote.PrivateFileApiService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The branch order *is* the behaviour here, and one branch is the opposite of what it looks like: a
 * **2xx is an error**. `api/files/<key>` is bound to the `named("privateFileRetrofit")` client,
 * which does not follow redirects on purpose — the point of the call is the `Location` header, and
 * following it would hand the storage host an `Authorization` header on top of the URL's own
 * signature. So a 2xx means the route streamed the bytes instead of handing back a URL, and there
 * is nothing to give a plain consumer such as Coil or `DownloadManager`.
 *
 * [StorageReferenceTest] already pins the key parsing; what is pinned here is which of the two
 * routes a reference takes and what comes back from each.
 */
class AssetUrlResolverImplTest {

    private val api = mockk<PrivateFileApiService>()
    private val resolver = AssetUrlResolverImpl(api)

    // region references that never reach the network

    @Test
    fun `a reference with no key in it is refused before any request is made`() = runTest {
        listOf("", "   ", "https://", "http://cdn01-sgp.janjianaja.net").forEach { reference ->
            val result = resolver.resolve(reference)

            assertTrue(reference, result is Resource.Error)
            assertEquals("Berkas tidak tersedia", result.message)
        }

        coVerify(exactly = 0) { api.resolvePrivateFile(any()) }
    }

    @Test
    fun `a public asset is answered from the CDN without a round trip`() = runTest {
        val result = resolver.resolve("core/announcements/2026-08/banner.jpg")

        assertTrue(result is Resource.Success)
        assertEquals("https://cdn01-sgp.janjianaja.net/core/announcements/2026-08/banner.jpg", result.data)
        coVerify(exactly = 0) { api.resolvePrivateFile(any()) }
    }

    @Test
    fun `a public asset already given as an absolute URL is handed back unchanged`() = runTest {
        val url = "https://cdn01-sgp.janjianaja.net/core/announcements/2026-08/banner.jpg"

        val result = resolver.resolve(url)

        assertTrue(result is Resource.Success)
        assertEquals(url, result.data)
    }

    /**
     * The public URL is built from the reference *as supplied*, not from the normalised key — so a
     * public object handed over as an `api/files/...` route comes back with that prefix still glued
     * on. Pinned as it behaves: the shape is only ever produced for private objects in practice, and
     * quietly re-normalising here would change what every existing caller receives.
     */
    @Test
    fun `the CDN URL is built from the original reference, not from the normalised key`() = runTest {
        val result = resolver.resolve("/api/files/core/announcements/2026-08/banner.jpg")

        assertTrue(result is Resource.Success)
        assertEquals(
            "https://cdn01-sgp.janjianaja.net//api/files/core/announcements/2026-08/banner.jpg",
            result.data,
        )
    }

    // endregion

    // region the authenticated route

    @Test
    fun `a private object is exchanged for the Location header of the 307`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } returns
            redirect(307, location = "https://cdn01-sgp.janjianaja.net/core/letters/17-ab/surat.pdf?X-Amz-Signature=abc")

        val result = resolver.resolve("core/letters/17-ab/surat.pdf")

        assertTrue(result is Resource.Success)
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/letters/17-ab/surat.pdf?X-Amz-Signature=abc",
            result.data,
        )
    }

    @Test
    fun `the normalised key is what travels, signature and route prefix stripped`() = runTest {
        val key = slot<String>()
        coEvery { api.resolvePrivateFile(capture(key)) } returns redirect(307, location = "https://presigned/")

        resolver.resolve("https://cdn01-sgp.janjianaja.net/core/letters/17-ab/surat.pdf?X-Amz-Signature=abc")

        assertEquals("core/letters/17-ab/surat.pdf", key.captured)
    }

    @Test
    fun `every private folder takes the authenticated route`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } returns redirect(307, location = "https://presigned/")

        listOf(
            "core/letters/17-ab/surat.pdf",
            "core/submissions/9-cd/tugas.pdf",
            "core/alumni/ijazah/3-ef/ijazah.pdf",
            "core/temp/1-gh/belum-dipromosikan.jpg",
        ).forEach { reference ->
            val result = resolver.resolve(reference)

            assertTrue(reference, result is Resource.Success)
            assertEquals(reference, "https://presigned/", result.data)
        }
    }

    /**
     * A 2xx is the failure that reads least like one. The client does not follow redirects, so a
     * success status means the route answered with bytes rather than with a URL.
     */
    @Test
    fun `a 2xx is an error, because a streamed body leaves no URL to hand on`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } returns Response.success("".toResponseBody(null))

        val result = resolver.resolve("core/letters/17-ab/surat.pdf")

        assertTrue(result is Resource.Error)
        assertEquals("Gagal membuka berkas: tautan unduhan tidak diberikan server", result.message)
    }

    @Test
    fun `a redirect with no Location header is the same failure`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } returns redirect(307, location = null)

        val result = resolver.resolve("core/letters/17-ab/surat.pdf")

        assertTrue(result is Resource.Error)
        assertEquals("Gagal membuka berkas: 307", result.message)
    }

    @Test
    fun `403 and 404 are told apart, and anything else keeps its status`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } returns Response.error(403, "".toResponseBody(null))
        assertEquals("Tidak punya akses ke berkas ini", resolver.resolve("core/letters/a/b.pdf").message)

        coEvery { api.resolvePrivateFile(any()) } returns Response.error(404, "".toResponseBody(null))
        assertEquals("Berkas tidak ditemukan di penyimpanan", resolver.resolve("core/letters/a/b.pdf").message)

        coEvery { api.resolvePrivateFile(any()) } returns Response.error(500, "".toResponseBody(null))
        assertEquals("Gagal membuka berkas: 500", resolver.resolve("core/letters/a/b.pdf").message)
    }

    // endregion

    // region transport failures

    /**
     * The offline flag is what lets a caller queue the download instead of showing an error the
     * reader can do nothing about, so it is set here and only here.
     */
    @Test
    fun `a dropped connection is flagged offline`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } throws IOException("connection reset")

        val result = resolver.resolve("core/letters/17-ab/surat.pdf")

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
        assertTrue((result as Resource.Error).isOffline)
    }

    @Test
    fun `an HttpException is a server error and is not offline`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } throws
            HttpException(Response.error<Any>(502, "".toResponseBody(null)))

        val result = resolver.resolve("core/letters/17-ab/surat.pdf")

        assertTrue(result is Resource.Error)
        assertEquals("Terjadi kesalahan server", result.message)
        assertFalse((result as Resource.Error).isOffline)
    }

    @Test
    fun `anything else keeps its own message`() = runTest {
        coEvery { api.resolvePrivateFile(any()) } throws IllegalStateException("unexpected end of stream")

        val result = resolver.resolve("core/letters/17-ab/surat.pdf")

        assertTrue(result is Resource.Error)
        assertEquals("unexpected end of stream", result.message)
    }

    // endregion

    /**
     * The retrofit call is answered with a *raw* response carrying the status and headers, because a
     * 307 is not a success as far as retrofit is concerned — which is the whole reason the resolver
     * reads `raw().header("Location")` rather than the body.
     */
    private fun redirect(code: Int, location: String?): Response<ResponseBody> {
        val raw = okhttp3.Response.Builder()
            .request(
                Request.Builder()
                    .url("https://sims.sman1samarinda.sch.id/api/files/core/letters/17-ab/surat.pdf")
                    .build(),
            )
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Temporary Redirect")
            .body("".toResponseBody(null))
            .apply { location?.let { header("Location", it) } }
            .build()

        return Response.error("".toResponseBody(null), raw)
    }
}
