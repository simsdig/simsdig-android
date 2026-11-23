package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.feature.letter.LETTER_APPROVALS_JSON
import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.remote.dto.LetterRequestDecisionRequest
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.lettersResponse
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

/** The approvals list and the approver's decision (SG-497); E-6300xx are the request-approval codes. */
class LetterRepositoryApprovalTest {

    private val api = mockk<LetterApiService>()
    private val repository = LetterRepositoryImpl(api)

    private fun <T> failure(code: Int, json: String): Response<T> =
        Response.error(code, json.toResponseBody("application/json".toMediaType()))

    private fun errorJson(code: String) = """{"errors":[{"code":"$code","field":"_root"}]}"""

    @Test
    fun `approvals map the page and the type names`() = runTest {
        coEvery { api.getApprovals(any(), any()) } returns Response.success(lettersResponse(LETTER_APPROVALS_JSON))

        val result = repository.getApprovals(1)

        assertTrue(result is Resource.Success)
        assertEquals(listOf("letter-9", "letter-10"), result.data!!.items.map { it.id })
        assertEquals("Berkelakuan Baik", result.data!!.items[0].typeName)
        assertTrue(result.data!!.hasMore)
        coVerify { api.getApprovals(1, any()) }
    }

    @Test
    fun `a decision posts the mapped body and a success clears the list cache`() = runTest {
        coEvery { api.getUserLetters() } returns Response.success(lettersResponse("""{"success":true,"result":[{"id":"a"}]}"""))
        coEvery { api.decideRequest(any(), any()) } returns Response.success(LetterResponse(success = true))

        repository.getUserLetters(forceRefresh = false)
        repository.getUserLetters(forceRefresh = false)
        coVerify(exactly = 1) { api.getUserLetters() }

        val result = repository.decideRequest("letter-9", RequestDecision.Decline(" Poin tinggi "))

        assertTrue(result is Resource.Success)
        coVerify { api.decideRequest("letter-9", match<LetterRequestDecisionRequest> { it.action == "REJECT_REQUEST" && it.note == "Poin tinggi" }) }
        repository.getUserLetters(forceRefresh = false)
        coVerify(exactly = 2) { api.getUserLetters() }
    }

    @Test
    fun `E-630012, E-630013 and E-630014 fall back to their Indonesian text`() = runTest {
        mapOf(
            "E-630012" to "Anda bukan penyetuju pengajuan ini",
            "E-630013" to "Pengajuan ini tidak sedang menunggu persetujuan",
            "E-630014" to "Aksi ini tidak berlaku untuk pengajuan jenis ini",
        ).forEach { (code, text) ->
            coEvery { api.decideRequest(any(), any()) } returns failure(409, errorJson(code))

            val result = repository.decideRequest("letter-9", RequestDecision.Approve())

            require(result is Resource.Error)
            assertEquals(code, result.code)
            assertTrue(code, result.message!!.startsWith(text))
            assertTrue(result.isRefused)
        }
    }

    @Test
    fun `a failed decision does not clear the cache`() = runTest {
        coEvery { api.getUserLetters() } returns Response.success(lettersResponse("""{"success":true,"result":[]}"""))
        coEvery { api.decideRequest(any(), any()) } returns failure(409, errorJson("E-630013"))

        repository.getUserLetters(forceRefresh = false)
        repository.decideRequest("letter-9", RequestDecision.Approve())
        repository.getUserLetters(forceRefresh = false)

        coVerify(exactly = 1) { api.getUserLetters() }
    }

    @Test
    fun `an empty body, a success of false, offline and cancellation behave as on every other call`() = runTest {
        coEvery { api.getApprovals(any(), any()) } returns Response.success<LettersResponse>(null)
        assertEquals(ErrorMessages.EMPTY_RESPONSE, repository.getApprovals(1).message)

        coEvery { api.getApprovals(any(), any()) } returns Response.success(LettersResponse(success = false, message = "Gagal"))
        assertEquals("Gagal", repository.getApprovals(1).message)

        coEvery { api.decideRequest(any(), any()) } throws IOException("no route")
        val offline = repository.decideRequest("l", RequestDecision.Approve()) as Resource.Error
        assertTrue(offline.isOffline)

        coEvery { api.decideRequest(any(), any()) } throws CancellationException("gone")
        assertTrue(runCatching { repository.decideRequest("l", RequestDecision.Approve()) }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun `a 401 on the approvals list is unauthorized`() = runTest {
        coEvery { api.getApprovals(any(), any()) } returns failure(401, errorJson("E-100003"))

        val result = repository.getApprovals(1) as Resource.Error

        assertTrue(result.isUnauthorized)
        assertFalse(result.isOffline)
    }
}
