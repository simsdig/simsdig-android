package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.feature.letter.DISPOSITION_VIEW_JSON
import com.android.feature.letter.data.remote.DispositionApiService
import com.android.feature.letter.data.remote.dto.disposition.DispositionCloseRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.disposition.DispositionViewDto
import com.android.feature.letter.dispositionEnvelope
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.DispositionListView
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class DispositionRepositoryImplTest {

    private val api = mockk<DispositionApiService>()
    private val repository = DispositionRepositoryImpl(api)

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaType())

    private fun <T> failure(code: Int, json: String): Response<T> = Response.error(code, errorBody(json))

    @Test
    fun `a successful view maps the disposition and the can flags`() = runTest {
        coEvery { api.getLetterDisposition("il-1") } returns Response.success(dispositionEnvelope(DISPOSITION_VIEW_JSON))

        val result = repository.getLetterDisposition("il-1")

        assertTrue(result is Resource.Success)
        assertEquals("disp-1", result.data?.disposition?.id)
        assertTrue(result.data!!.can.forward)
    }

    @Test
    fun `E-610010 with no server message falls back to the Indonesian text and carries the code`() = runTest {
        coEvery { api.close(any(), any()) } returns failure(
            403, """{"errors":[{"code":"E-610010","field":"_root"}]}"""
        )

        val result = repository.closeDisposition("disp-1", CloseDisposition.Archived())

        require(result is Resource.Error)
        assertEquals("Disposisi ini tidak sedang Anda pegang (E-610010)", result.message)
        assertEquals("E-610010", result.code)
        assertTrue(result.isRefused)
        assertFalse(result.isOffline)
    }

    @Test
    fun `the server's own message wins over the table`() = runTest {
        coEvery { api.getLetterDisposition(any()) } returns failure(
            403, """{"message":"Pesan server","errors":[{"code":"E-610010","field":"_root","message":"Pesan server"}]}"""
        )

        val result = repository.getLetterDisposition("il-1")

        require(result is Resource.Error)
        assertEquals("Pesan server (E-610010)", result.message)
    }

    @Test
    fun `a field error passes through fieldErrors`() = runTest {
        coEvery { api.forward(any(), any()) } returns failure(
            400, """{"errors":[{"code":"E-610008","field":"recipient","message":"Penerima baru tidak boleh pemegang disposisi saat ini"}]}"""
        )

        val result = repository.forwardDisposition(
            "disp-1",
            com.android.feature.letter.domain.model.disposition.DispositionRecipient.Person("u"),
            com.android.feature.letter.domain.model.disposition.Instruction.FOLLOW_UP,
            null,
        )

        require(result is Resource.Error)
        assertEquals("recipient", result.fieldErrors.single().field)
    }

    @Test
    fun `an IOException is reported offline`() = runTest {
        coEvery { api.getRoles() } throws IOException("no route")

        val result = repository.getRoles()

        require(result is Resource.Error)
        assertTrue(result.isOffline)
        assertEquals(ErrorMessages.CONNECTION_ERROR, result.message)
    }

    @Test
    fun `a cancelled call propagates instead of becoming an error`() = runTest {
        coEvery { api.getRoles() } throws CancellationException("scope gone")

        val thrown = runCatching { repository.getRoles() }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }

    @Test
    fun `a 401 is flagged unauthorized`() = runTest {
        coEvery { api.getRoles() } returns failure(401, """{"errors":[{"code":"E-100003","field":"_root","message":"Sesi berakhir"}]}""")

        val result = repository.getRoles()

        require(result is Resource.Error)
        assertTrue(result.isUnauthorized)
    }

    @Test
    fun `an empty body and a success of false are errors`() = runTest {
        coEvery { api.getRoles() } returns Response.success(null)
        assertEquals(ErrorMessages.EMPTY_RESPONSE, repository.getRoles().message)

        coEvery { api.getRoles() } returns Response.success(DispositionEnvelope(success = false, message = "Gagal"))
        assertEquals("Gagal", repository.getRoles().message)
    }

    @Test
    fun `a result that is null where one is required is a parse error`() = runTest {
        coEvery { api.getLetterDisposition(any()) } returns Response.success(DispositionEnvelope<DispositionViewDto>(success = true))

        assertEquals(ErrorMessages.PARSE_ERROR, repository.getLetterDisposition("il-1").message)
    }

    @Test
    fun `overdue is sent only when on, and the close body is the mapped request`() = runTest {
        coEvery { api.getDispositions(any(), any(), any(), any()) } returns Response.success(
            DispositionEnvelope(result = emptyList<DispositionDto?>(), success = true)
        )
        coEvery { api.close(any(), any()) } returns Response.success(
            DispositionEnvelope(result = DispositionDto(id = "disp-1", status = "CLOSED", result = "ARCHIVED"), success = true)
        )

        repository.getDispositions(DispositionListView.MONITOR, overdueOnly = false)
        repository.getDispositions(DispositionListView.MONITOR, overdueOnly = true, page = 2)
        val closed = repository.closeDisposition("disp-1", CloseDisposition.Archived("ok"))

        coVerify { api.getDispositions("MONITOR", null, 1, any()) }
        coVerify { api.getDispositions("MONITOR", true, 2, any()) }
        coVerify { api.close("disp-1", match<DispositionCloseRequest> { it.result == "ARCHIVED" && it.note == "ok" }) }
        assertTrue(closed is Resource.Success)
        assertNull(closed.data?.item?.deadline)
    }
}
