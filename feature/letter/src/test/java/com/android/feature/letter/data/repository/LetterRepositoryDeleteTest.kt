package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.remote.dto.LettersResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import okhttp3.Response as OkHttpResponse

/**
 * `DELETE /api/letters/{letterId}` answers `204 No Content` (CR-583) — the body is empty, so the
 * repository must treat `isSuccessful` as the whole success signal rather than unwrapping a body
 * or checking a `success` flag the way every other letter call does.
 */
class LetterRepositoryDeleteTest {

    private val apiService = mockk<LetterApiService>()
    private val repository = LetterRepositoryImpl(apiService)

    @Test
    fun `a 204 with no body is a success`() = runTest {
        coEvery { apiService.deleteLetter("letter-1") } returns noContent()

        val result = repository.deleteLetter("letter-1")

        assertTrue(result is Resource.Success)
    }

    @Test
    fun `a rejected delete surfaces the server message`() = runTest {
        coEvery { apiService.deleteLetter("letter-1") } returns Response.error(
            403,
            """{"message":"Anda tidak memiliki akses"}""".toResponseBody("application/json".toMediaType())
        )

        val result = repository.deleteLetter("letter-1")

        assertTrue(result is Resource.Error)
        assertEquals("Anda tidak memiliki akses", (result as Resource.Error).message)
    }

    @Test
    fun `a successful delete drops the cached list so the next read refetches`() = runTest {
        coEvery { apiService.getUserLetters() } returns Response.success(
            LettersResponse(result = emptyList(), success = true)
        )
        coEvery { apiService.deleteLetter("letter-1") } returns noContent()

        repository.getUserLetters()
        repository.deleteLetter("letter-1")
        repository.getUserLetters()

        // Twice, not once: without the invalidation the second read would sit on the 2-minute cache
        // and still show the letter that was just deleted.
        coVerify(exactly = 2) { apiService.getUserLetters() }
    }

    private fun noContent(): Response<Unit> = Response.success(
        null,
        OkHttpResponse.Builder()
            .code(204)
            .message("No Content")
            .protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/api/letters/letter-1").build())
            .build()
    )
}
