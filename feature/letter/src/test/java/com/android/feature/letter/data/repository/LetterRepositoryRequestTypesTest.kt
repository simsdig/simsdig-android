package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.remote.dto.LetterTypesResponse
import com.android.feature.letter.letterTypesResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** `GET /letters/types` and the E-6300xx / E-3500xx refusals of a create or a resubmit. */
class LetterRepositoryRequestTypesTest {

    private val api = mockk<LetterApiService>()
    private val repository = LetterRepositoryImpl(api)

    private fun <T> failure(code: Int, json: String): Response<T> =
        Response.error(code, json.toResponseBody("application/json".toMediaType()))

    private fun errorJson(code: String, message: String? = null) = buildString {
        append("""{"errors":[{"code":"$code","field":"_root"""")
        if (message != null) append(""","message":"$message"""")
        append("}]}")
    }

    @Test
    fun `the types are mapped and every type is returned, the use case does the filtering`() = runTest {
        coEvery { api.getRequestTypes() } returns Response.success(letterTypesResponse())

        val result = repository.getRequestTypes()

        assertTrue(result is Resource.Success)
        assertEquals(4, result.data!!.size)
        coVerify(exactly = 1) { api.getRequestTypes() }
    }

    @Test
    fun `an empty result is an empty list, not an error`() = runTest {
        coEvery { api.getRequestTypes() } returns Response.success(LetterTypesResponse(result = null, success = true))

        assertEquals(emptyList<Any>(), repository.getRequestTypes().data)
    }

    @Test
    fun `an error envelope carries its code and falls back to the Indonesian text`() = runTest {
        coEvery { api.getRequestTypes() } returns failure(400, errorJson("E-630001"))

        val result = repository.getRequestTypes()

        require(result is Resource.Error)
        assertEquals("E-630001", result.code)
        assertTrue(result.message!!.startsWith("Jenis surat ini tidak tersedia"))
        assertTrue(result.isRefused)
    }

    @Test
    fun `a 401 is unauthorized`() = runTest {
        coEvery { api.getRequestTypes() } returns failure(401, errorJson("E-100001"))

        assertTrue((repository.getRequestTypes() as Resource.Error).isUnauthorized)
    }

    @Test
    fun `an empty body, a success of false, offline and cancellation behave as on every other call`() = runTest {
        coEvery { api.getRequestTypes() } returns Response.success(null)
        assertEquals("Data tidak ditemukan", repository.getRequestTypes().message)

        coEvery { api.getRequestTypes() } returns Response.success(LetterTypesResponse(success = false, message = "Ditolak"))
        val refused = repository.getRequestTypes()
        assertEquals("Ditolak", refused.message)
        assertTrue((refused as Resource.Error).isRefused)

        coEvery { api.getRequestTypes() } throws IOException()
        val offline = repository.getRequestTypes()
        assertTrue((offline as Resource.Error).isOffline)

        coEvery { api.getRequestTypes() } throws CancellationException("cancelled")
        try {
            repository.getRequestTypes()
            assertFalse("cancellation must unwind", true)
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }

    @Test
    fun `every new refusal code has its Indonesian fallback`() {
        listOf(
            "E-630001", "E-630004", "E-630005", "E-630006", "E-630008", "E-630009", "E-630010", "E-630011",
            "E-630025", "E-350006", "E-350014", "E-350015", "E-350017", "E-350018",
        ).forEach { code ->
            assertTrue(code, !LetterMessages.forCode(code).isNullOrBlank())
        }
        assertEquals("Jenis surat ini hanya untuk murid aktif", LetterMessages.forCode("E-630004"))
        assertEquals("Jenis surat ini hanya untuk alumni", LetterMessages.forCode("E-630005"))
        assertEquals("Jenis surat ini hanya untuk GTK", LetterMessages.forCode("E-630006"))
    }
}
