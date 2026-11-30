package com.android.feature.letter.ui.upload

import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LetterAttachmentUploaderTest {

    private val uploadRepository: UploadRepository = mockk()
    private val client: OkHttpClient = mockk()
    private val call: Call = mockk()
    private val presigns = mutableListOf<CreatePresigned>()
    private var putCode = 200
    private var compressAnswer: ByteArray? = ByteArray(10)
    private var compressed = 0

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        coEvery { uploadRepository.createPresignedUrl(any()) } answers {
            val request = firstArg<CreatePresigned>()
            presigns += request
            Resource.Success(Presigned(success = true, uploadUrl = "https://storage.test/up/${request.fileName}", key = "letters/staged/${request.fileName}"))
        }
        every { client.newCall(any()) } returns call
        every { call.execute() } answers {
            Response.Builder()
                .request(Request.Builder().url("https://storage.test/up").build())
                .protocol(Protocol.HTTP_1_1).code(putCode).message("x").body("".toResponseBody(null)).build()
        }
    }

    private fun uploader(type: String = "LETTER") = LetterAttachmentUploader(
        uploader = LetterFileUploader(CreatePresignedUrlUseCase(uploadRepository), client, dispatcher, type),
        work = dispatcher,
        compressImage = { compressed++; compressAnswer },
    )

    private fun file(name: String, mime: String, size: Int) = PickedFile.Read(name, mime, ByteArray(size))

    @Test
    fun `a small pdf is uploaded untouched as a DOCUMENT with the presign type given`() = runTest {
        val result = uploader("LETTER").upload(file("kk.pdf", "application/pdf", 1000))

        assertEquals(
            AttachmentUploadResult.Uploaded(UploadedFile("kk.pdf", "letters/staged/kk.pdf", "DOCUMENT")),
            result,
        )
        assertEquals("LETTER", presigns.single().type)
        assertEquals(1000L, presigns.single().fileSize)
        assertEquals(0, compressed)
    }

    @Test
    fun `a pdf over 2 MiB is refused and nothing is presigned`() = runTest {
        val result = uploader().upload(file("besar.pdf", "application/pdf", MAX_UPLOAD_BYTES + 1))

        assertEquals(AttachmentUploadResult.Refused("Ukuran file harus di bawah 2 MB"), result)
        assertTrue(presigns.isEmpty())
        assertEquals(0, compressed)
    }

    @Test
    fun `a pdf exactly 2 MiB is accepted`() = runTest {
        val result = uploader().upload(file("pas.pdf", "application/pdf", MAX_UPLOAD_BYTES))

        assertTrue(result is AttachmentUploadResult.Uploaded)
    }

    @Test
    fun `a pdf the picker already found too large gets the same message`() = runTest {
        val result = uploader().upload(PickedFile.TooLarge("besar.pdf", "application/pdf"))

        assertEquals(AttachmentUploadResult.Refused("Ukuran file harus di bawah 2 MB"), result)
    }

    @Test
    fun `a small image goes up as it is, as a PHOTO`() = runTest {
        val result = uploader().upload(file("ktp.png", "image/png", 5000))

        assertEquals(AttachmentUploadResult.Uploaded(UploadedFile("ktp.png", "letters/staged/ktp.png", "PHOTO")), result)
        assertEquals(0, compressed)
        assertEquals("image/png", presigns.single().fileType)
    }

    @Test
    fun `an image over 2 MiB is compressed and renamed jpg`() = runTest {
        compressAnswer = ByteArray(1234)

        val result = uploader().upload(file("foto.heic.png", "image/png", MAX_UPLOAD_BYTES + 5))

        assertEquals(1, compressed)
        assertEquals(AttachmentUploadResult.Uploaded(UploadedFile("foto.heic.jpg", "letters/staged/foto.heic.jpg", "PHOTO")), result)
        assertEquals(1234L, presigns.single().fileSize)
        assertEquals("image/jpeg", presigns.single().fileType)
    }

    @Test
    fun `an image that cannot be shrunk is refused`() = runTest {
        compressAnswer = null

        val result = uploader().upload(file("raksasa.jpg", "image/jpeg", MAX_UPLOAD_BYTES + 1))

        assertEquals(AttachmentUploadResult.Refused("Gambar tidak bisa dikecilkan sampai di bawah 2 MB"), result)
        assertTrue(presigns.isEmpty())
    }

    @Test
    fun `other formats and unreadable files are refused`() = runTest {
        assertEquals(AttachmentUploadResult.Refused("Format file tidak didukung."), uploader().upload(file("a.docx", "application/msword", 10)))
        assertTrue(uploader().upload(PickedFile.Unreadable("a.pdf", "application/pdf")) is AttachmentUploadResult.Refused)
        assertEquals(
            AttachmentUploadResult.Refused("Ukuran file terlalu besar"),
            uploader().upload(PickedFile.TooLarge("a.jpg", "image/jpeg")),
        )
    }

    @Test
    fun `a failed PUT is a refusal`() = runTest {
        putCode = 500

        val result = uploader().upload(file("kk.pdf", "application/pdf", 10))

        assertEquals(AttachmentUploadResult.Refused("Gagal mengunggah berkas ke server"), result)
    }

    @Test
    fun `a refused presign passes the server's message on`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns Resource.Error("Kuota penuh")

        val result = uploader().upload(file("kk.pdf", "application/pdf", 10))

        assertEquals(AttachmentUploadResult.Refused("Kuota penuh"), result)
    }

    @Test
    fun `the presign type is whatever the caller asked for`() = runTest {
        uploader("DISPOSITION").upload(file("kk.pdf", "application/pdf", 10))

        assertEquals("DISPOSITION", presigns.single().type)
        coVerify(exactly = 1) { uploadRepository.createPresignedUrl(any()) }
    }
}
