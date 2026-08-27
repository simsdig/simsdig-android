package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.feature.extracurricular.FakeUploadRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The two-step upload, and the four ways it can refuse.
 *
 * Nothing here reaches the bucket's credentials: `POST api/presigned` names the destination and
 * hands back a one-shot URL, then the bytes go straight to it. What comes back to the caller is the
 * **storage key**, never the preview URL — the server prefixes the CDN host itself, so a URL written
 * into the club record would come back doubled.
 *
 * The two pre-flight refusals matter most: both are checks the server also makes, and making them
 * here is what keeps a 5 MB read off the wire only to be rejected at the far end.
 */
class UploadExtracurricularImageUseCaseTest {

    private val uploads = FakeUploadRepository()
    private val client = mockk<OkHttpClient>()

    /** Every PUT actually attempted, so a test can say whether the network was reached at all. */
    private val attempted = mutableListOf<Request>()

    private var putCode = 200
    private var putThrows: IOException? = null

    init {
        every { client.newCall(any()) } answers {
            val request = firstArg<Request>()
            attempted += request
            mockk<Call> {
                every { execute() } answers {
                    putThrows?.let { throw it }
                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(putCode)
                        .message(if (putCode < 400) "OK" else "Server Error")
                        .body("".toResponseBody(null))
                        .build()
                }
            }
        }
    }

    private fun useCase() = UploadExtracurricularImageUseCase(
        createPresignedUrl = CreatePresignedUrlUseCase(uploads),
        uploadClient = client,
    )

    private suspend fun upload(
        fileName: String = "banner.webp",
        mimeType: String = "image/webp",
        bytes: ByteArray = ByteArray(1024),
    ) = useCase()(fileName = fileName, mimeType = mimeType, bytes = bytes)

    // ---------- pre-flight ----------

    /** 5 MB is the ceiling the presigned endpoint enforces; asking for more is a wasted round trip. */
    @Test
    fun `an image over five megabytes never leaves the device`() = runTest {
        val result = upload(bytes = ByteArray(5 * 1024 * 1024 + 1))

        assertEquals("Ukuran gambar maksimal 5 MB", (result as Resource.Error).message)
        assertTrue(uploads.requests.isEmpty())
        assertTrue(attempted.isEmpty())
    }

    @Test
    fun `an image of exactly five megabytes is allowed through`() = runTest {
        val result = upload(bytes = ByteArray(5 * 1024 * 1024))

        assertTrue(result is Resource.Success)
    }

    @Test
    fun `a format the server does not accept never leaves the device either`() = runTest {
        val result = upload(mimeType = "image/gif")

        assertEquals("Gunakan gambar JPG, PNG, atau WEBP", (result as Resource.Error).message)
        assertTrue(uploads.requests.isEmpty())
        assertTrue(attempted.isEmpty())
    }

    @Test
    fun `jpeg png and webp all pass the allowlist`() = runTest {
        listOf("image/jpeg", "image/png", "image/webp").forEach { mime ->
            assertTrue(mime, upload(mimeType = mime) is Resource.Success)
        }
        assertEquals(3, uploads.requests.size)
    }

    // ---------- the presigned step ----------

    @Test
    fun `the presigned request names the destination and the file it is for`() = runTest {
        upload(fileName = "latihan.png", mimeType = "image/png", bytes = ByteArray(2048))

        val request = uploads.requests.single()
        assertEquals("latihan.png", request.fileName)
        assertEquals(2048L, request.fileSize)
        assertEquals("EXTRACURRICULAR", request.type)
        assertEquals("image/png", request.fileType)
    }

    /** The flow emits Loading first; only the last Success or Error decides the outcome. */
    @Test
    fun `a refused presigned call is reported in the server's own words`() = runTest {
        uploads.answer = { Resource.Error("fileType: Format tidak didukung") }

        val result = upload()

        assertEquals("fileType: Format tidak didukung", (result as Resource.Error).message)
        assertTrue("nothing is PUT when there is nowhere to PUT it", attempted.isEmpty())
    }

    @Test
    fun `a presigned call that answers nothing at all still fails with a message`() = runTest {
        uploads.answer = { Resource.Loading() }

        assertEquals("Gagal menyiapkan unggahan", (upload() as Resource.Error).message)
    }

    @Test
    fun `a blank upload url is no upload url`() = runTest {
        uploads.answer = { Resource.Success(Presigned(uploadUrl = "   ", key = "temp/x.webp")) }

        assertEquals("Gagal menyiapkan unggahan", (upload() as Resource.Error).message)
        assertTrue(attempted.isEmpty())
    }

    @Test
    fun `a blank key is no key`() = runTest {
        uploads.answer = { Resource.Success(Presigned(uploadUrl = "https://s3.test/upload", key = "  ")) }

        assertEquals("Gagal menyiapkan unggahan", (upload() as Resource.Error).message)
        assertTrue("the key is checked before the bytes are sent", attempted.isEmpty())
    }

    @Test
    fun `a presigned answer with neither url nor key fails the same way`() = runTest {
        uploads.answer = { Resource.Success(Presigned()) }

        assertEquals("Gagal menyiapkan unggahan", (upload() as Resource.Error).message)
    }

    // ---------- the PUT ----------

    @Test
    fun `the bytes are PUT straight at the presigned url with their own content type`() = runTest {
        upload(mimeType = "image/png")

        val request = attempted.single()
        assertEquals("PUT", request.method)
        assertEquals("https://s3.test/upload", request.url.toString())
        assertEquals("image/png", request.header("Content-Type"))
    }

    /**
     * What the club record stores is the staging key. The preview URL is a same-origin authenticated
     * route for an object that has not been promoted yet — writing it back would store a URL where
     * the server expects a key.
     */
    @Test
    fun `a successful upload hands back the storage key, never the preview url`() = runTest {
        uploads.answer = {
            Resource.Success(
                Presigned(
                    uploadUrl = "https://s3.test/upload",
                    previewUrl = "https://api.test/api/files/temp/EXTRACURRICULAR/banner.webp",
                    key = "temp/EXTRACURRICULAR/banner.webp",
                )
            )
        }

        val result = upload()

        assertEquals("temp/EXTRACURRICULAR/banner.webp", (result as Resource.Success).data)
    }

    @Test
    fun `a refused PUT is reported as a failed upload`() = runTest {
        putCode = 403

        assertEquals("Gagal mengunggah gambar", (upload() as Resource.Error).message)
        assertEquals(1, attempted.size)
    }

    /** `runCatching { … }.getOrDefault(false)` — a dropped connection is an upload that failed. */
    @Test
    fun `a PUT that throws is an upload that failed, not a crash`() = runTest {
        putThrows = IOException("connection reset")

        assertEquals("Gagal mengunggah gambar", (upload() as Resource.Error).message)
    }
}
