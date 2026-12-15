package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.feature.letter.OUTGOING_DETAIL_JSON
import com.android.feature.letter.OUTGOING_ROLES_JSON
import com.android.feature.letter.data.remote.OutgoingLetterApiService
import com.android.feature.letter.data.remote.dto.LetterEnvelope
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingLetterDto
import com.android.feature.letter.outgoingEnvelope
import com.android.feature.letter.outgoingRolesEnvelope
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class OutgoingLetterRepositoryImplTest {

    private val api = mockk<OutgoingLetterApiService>()
    private val repository = OutgoingLetterRepositoryImpl(api)

    private fun <T> failure(code: Int, json: String): Response<T> =
        Response.error(code, json.toResponseBody("application/json".toMediaType()))

    private fun errorJson(code: String, message: String? = null) = buildString {
        append("""{"errors":[{"code":"$code","field":"_root"""")
        if (message != null) append(""","message":"$message"""")
        append("}]}")
    }

    @Test
    fun `a detail read maps the letter and the can flags`() = runTest {
        coEvery { api.getOutgoingLetter("ol-1") } returns Response.success(outgoingEnvelope(OUTGOING_DETAIL_JSON))

        val result = repository.getOutgoingLetter("ol-1")

        assertTrue(result is Resource.Success)
        assertEquals(2, result.data?.versions?.size)
        assertTrue(result.data!!.can.review)
    }

    @Test
    fun `the roles are read from their own endpoint`() = runTest {
        coEvery { api.getRoles() } returns Response.success(outgoingRolesEnvelope(OUTGOING_ROLES_JSON))

        assertTrue(repository.getRoles().data!!.principal)
    }

    @Test
    fun `every code in the table has its text`() {
        listOf("E-620001", "E-620027").forEach {
            assertTrue(it, OutgoingLetterMessages.forCode(it) != null)
        }
        assertEquals(null, OutgoingLetterMessages.forCode("E-620099"))
        assertEquals(null, OutgoingLetterMessages.forCode(null))
    }

    @Test
    fun `the server's own message wins over the table`() = runTest {
        coEvery { api.getOutgoingLetter(any()) } returns failure(403, errorJson("E-620027", "Pesan server"))

        val result = repository.getOutgoingLetter("ol-1")

        require(result is Resource.Error)
        assertTrue(result.message!!.startsWith("Pesan server"))
    }

    @Test
    fun `an unknown code falls back to the http text`() = runTest {
        coEvery { api.getRoles() } returns failure(500, "")

        val result = repository.getRoles()

        require(result is Resource.Error)
        assertEquals(ErrorMessages.httpError(500), result.message)
    }

    @Test
    fun `a 401 is unauthorized, an IOException is offline and a cancellation propagates`() = runTest {
        coEvery { api.getRoles() } returns failure(401, errorJson("E-100003", "Sesi berakhir"))
        assertTrue((repository.getRoles() as Resource.Error).isUnauthorized)

        coEvery { api.getRoles() } throws IOException("no route")
        val offline = repository.getRoles() as Resource.Error
        assertTrue(offline.isOffline)
        assertEquals(ErrorMessages.CONNECTION_ERROR, offline.message)

        coEvery { api.getRoles() } throws CancellationException("gone")
        assertTrue(runCatching { repository.getRoles() }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun `an empty body, a success of false and a missing result are each their own error`() = runTest {
        coEvery { api.getOutgoingLetter(any()) } returns Response.success(null)
        assertEquals(ErrorMessages.EMPTY_RESPONSE, repository.getOutgoingLetter("ol-1").message)

        coEvery { api.getOutgoingLetter(any()) } returns Response.success(LetterEnvelope<OutgoingLetterDto>(success = false, message = "Gagal"))
        val refused = repository.getOutgoingLetter("ol-1") as Resource.Error
        assertEquals("Gagal", refused.message)
        assertTrue(refused.isRefused)

        coEvery { api.getOutgoingLetter(any()) } returns Response.success(LetterEnvelope<OutgoingLetterDto>(success = true))
        assertEquals(ErrorMessages.PARSE_ERROR, repository.getOutgoingLetter("ol-1").message)
    }
}
