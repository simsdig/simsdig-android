package com.android.core.common.upload

import com.android.core.common.Resource
import com.android.core.common.upload.remote.PresignedApiService
import com.android.core.common.upload.remote.dto.PresignedRequest
import com.android.core.common.upload.remote.dto.PresignedResponse
import com.android.core.common.upload.remote.dto.ResultPresigned
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The error assembly is why this repository has its own message builder rather than using the shared
 * one. `POST /api/presigned` is called by the app itself, never by the reader, and it refuses on
 * exact enum values (`type`, `fileType`) and on `fileSize` — precisely the arguments a caller gets
 * wrong. Reading only the envelope `message` reported "Terjadi kesalahan: 400" and nothing else,
 * which is how the attendance photo went on failing silently.
 *
 * So this is the one place in the app that prefixes each field message with the field name.
 */
class UploadRepositoryImplTest {

    private val api = mockk<PresignedApiService>()
    private val repository = UploadRepositoryImpl(api)

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaTypeOrNull())

    // region the error assembly

    /**
     * A real refusal from `/presigned`, naming all three of the arguments it validates. Every field
     * is named in the output, in the order the server listed them, each with its own registry code.
     */
    @Test
    fun `a 400 names every argument the endpoint objected to`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.error(
            400,
            errorBody(
                """
                {
                  "success": false,
                  "message": "invalid request parameters or request body",
                  "errors": [
                    {"code":"E-100021","field":"type","message":"Jenis unggahan tidak dikenali"},
                    {"code":"E-100021","field":"fileType","message":"Tipe berkas tidak diizinkan"},
                    {"code":"E-100022","field":"fileSize","message":"Ukuran berkas melebihi batas"}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val result = repository.createPresignedUrl(CreatePresigned(fileName = "presensi.jpg"))

        assertTrue(result is Resource.Error)
        assertEquals(
            "type: Jenis unggahan tidak dikenali (E-100021) — " +
                "fileType: Tipe berkas tidak diizinkan (E-100021) — " +
                "fileSize: Ukuran berkas melebihi batas (E-100022)",
            result.message,
        )
    }

    @Test
    fun `a root error is shown ahead of the field detail, and repeats are collapsed`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.error(
            400,
            errorBody(
                """
                {
                  "message": "Bad Request",
                  "errors": [
                    {"code":"E-100020","field":"_root","message":"Unggahan ditolak"},
                    {"code":"E-100021","field":"fileType","message":"Tipe berkas tidak diizinkan"},
                    {"code":"E-100021","field":"fileType","message":"Tipe berkas tidak diizinkan"}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val result = repository.createPresignedUrl(CreatePresigned())

        assertEquals(
            "Unggahan ditolak (E-100020) — fileType: Tipe berkas tidak diizinkan (E-100021)",
            result.message,
        )
    }

    /** With no `errors[]` to read, the envelope message stands on its own. */
    @Test
    fun `a refusal carrying only a message reports that message`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.error(
            413,
            errorBody("""{"success":false,"message":"Berkas terlalu besar"}"""),
        )

        assertEquals("Berkas terlalu besar", repository.createPresignedUrl(CreatePresigned()).message)
    }

    /** And with nothing readable at all, the status is the last resort. */
    @Test
    fun `a refusal with an unreadable body falls back to the status`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns
            errorResponse(502, "<html><body>502 Bad Gateway</body></html>")

        assertEquals("Terjadi kesalahan: 502", repository.createPresignedUrl(CreatePresigned()).message)
    }

    // endregion

    // region the 2xx that is not a success

    @Test
    fun `a 2xx that reports success false is refused with the server's message`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.success(
            PresignedResponse(success = false, message = "Kuota penyimpanan habis"),
        )

        val result = repository.createPresignedUrl(CreatePresigned())

        assertTrue(result is Resource.Error)
        assertEquals("Kuota penyimpanan habis", result.message)
    }

    @Test
    fun `a 2xx reporting failure with no message at all still refuses`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.success(PresignedResponse(success = null))

        assertEquals("Terjadi kesalahan tidak terduga", repository.createPresignedUrl(CreatePresigned()).message)
    }

    @Test
    fun `an empty 2xx body is refused`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.success<PresignedResponse>(null)

        assertEquals("Data tidak ditemukan", repository.createPresignedUrl(CreatePresigned()).message)
    }

    // endregion

    // region the mapper

    @Test
    fun `the four arguments travel to the endpoint unchanged`() = runTest {
        val sent = slot<PresignedRequest>()
        coEvery { api.createPresignedUrl(capture(sent)) } returns
            Response.success(PresignedResponse(success = true, result = ResultPresigned()))

        repository.createPresignedUrl(
            CreatePresigned(
                fileName = "presensi-2026-08-27.jpg",
                fileSize = 248_913L,
                type = "ATTENDANCE",
                fileType = "image/jpeg",
            ),
        )

        assertEquals("presensi-2026-08-27.jpg", sent.captured.fileName)
        assertEquals(248_913L, sent.captured.fileSize)
        assertEquals("ATTENDANCE", sent.captured.type)
        assertEquals("image/jpeg", sent.captured.fileType)
    }

    /**
     * `previewUrl` is a same-origin authenticated route for a still-staged object, not a public CDN
     * URL — the caller passes it straight back into the owning resource so the server can promote it
     * (CR-485). It has to survive the mapping intact.
     */
    @Test
    fun `a granted presign carries the upload URL, the preview route and the key`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns Response.success(
            PresignedResponse(
                success = true,
                message = "OK",
                result = ResultPresigned(
                    uploadUrl = "https://cdn01-sgp.janjianaja.net/core/temp/1-ab/presensi.jpg?X-Amz-Signature=abc",
                    previewUrl = "/api/files/core/temp/1-ab/presensi.jpg",
                    key = "core/temp/1-ab/presensi.jpg",
                    expiresIn = 300,
                ),
            ),
        )

        val result = repository.createPresignedUrl(CreatePresigned(fileName = "presensi.jpg"))

        assertTrue(result is Resource.Success)
        val presigned = requireNotNull(result.data)
        assertEquals(true, presigned.success)
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/temp/1-ab/presensi.jpg?X-Amz-Signature=abc",
            presigned.uploadUrl,
        )
        assertEquals("/api/files/core/temp/1-ab/presensi.jpg", presigned.previewUrl)
        assertEquals("core/temp/1-ab/presensi.jpg", presigned.key)
        assertEquals("OK", presigned.message)
    }

    @Test
    fun `a success whose result block is missing maps to nulls rather than throwing`() = runTest {
        coEvery { api.createPresignedUrl(any()) } returns
            Response.success(PresignedResponse(success = true, result = null))

        val result = repository.createPresignedUrl(CreatePresigned())

        assertTrue(result is Resource.Success)
        assertNull(result.data?.uploadUrl)
        assertNull(result.data?.previewUrl)
        assertNull(result.data?.key)
    }

    // endregion

    // region transport failures

    @Test
    fun `a dropped connection is flagged offline so the caller can queue the upload`() = runTest {
        coEvery { api.createPresignedUrl(any()) } throws IOException("connection reset")

        val result = repository.createPresignedUrl(CreatePresigned())

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
        assertTrue((result as Resource.Error).isOffline)
    }

    @Test
    fun `an HttpException is a server error and anything else keeps its message`() = runTest {
        coEvery { api.createPresignedUrl(any()) } throws
            HttpException(Response.error<Any>(500, errorBody("")))
        val server = repository.createPresignedUrl(CreatePresigned())
        assertEquals("Terjadi kesalahan server", server.message)
        assertFalse((server as Resource.Error).isOffline)

        coEvery { api.createPresignedUrl(any()) } throws IllegalStateException("malformed JSON")
        assertEquals("malformed JSON", repository.createPresignedUrl(CreatePresigned()).message)
    }

    // endregion

    private fun errorResponse(code: Int, body: String): Response<PresignedResponse> =
        Response.error(code, body.toResponseBody("text/html".toMediaTypeOrNull()))
}
