package com.android.feature.letter.data.repository

import com.android.core.common.Resource
import com.android.feature.letter.OUTGOING_SHARED_JSON
import com.android.feature.letter.data.remote.OutgoingLetterApiService
import com.android.feature.letter.outgoingSharedEnvelope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/** The SHARED view of the outgoing letters, the Dokumen tab's second source (SG-499). */
class OutgoingLetterRepositorySharedTest {

    private val api = mockk<OutgoingLetterApiService>()
    private val repository = OutgoingLetterRepositoryImpl(api)

    @Test
    fun `shared letters ask for the SHARED view with no status and map the rows`() = runTest {
        coEvery { api.getOutgoingLetters(any(), any(), any(), any()) } returns Response.success(outgoingSharedEnvelope(OUTGOING_SHARED_JSON))

        val result = repository.getSharedLetters(1)

        coVerify { api.getOutgoingLetters("SHARED", null, 1, any()) }
        assertTrue(result is Resource.Success)
        assertEquals(listOf("ol-9", "ol-10", "ol-11"), result.data!!.items.map { it.id })
        assertEquals(40, result.data!!.total)
        assertTrue(result.data!!.hasMore)
    }

    @Test
    fun `the page asked for is the page sent`() = runTest {
        coEvery { api.getOutgoingLetters(any(), any(), any(), any()) } returns Response.success(outgoingSharedEnvelope(OUTGOING_SHARED_JSON))

        repository.getSharedLetters(3)

        coVerify { api.getOutgoingLetters("SHARED", null, 3, any()) }
    }

    @Test
    fun `an error envelope is reported with its code`() = runTest {
        coEvery { api.getOutgoingLetters(any(), any(), any(), any()) } returns Response.error(
            403,
            """{"errors":[{"code":"E-100003","field":"_root","message":"Tidak diizinkan"}]}""".toResponseBody("application/json".toMediaType()),
        )

        val result = repository.getSharedLetters(1)

        require(result is Resource.Error)
        assertEquals("E-100003", result.code)
        assertTrue(result.message!!.startsWith("Tidak diizinkan"))
    }

    @Test
    fun `offline and an empty body are told apart`() = runTest {
        coEvery { api.getOutgoingLetters(any(), any(), any(), any()) } throws IOException()
        assertTrue((repository.getSharedLetters(1) as Resource.Error).isOffline)

        coEvery { api.getOutgoingLetters(any(), any(), any(), any()) } returns Response.success(null)
        assertEquals("Data tidak ditemukan", repository.getSharedLetters(1).message)
    }
}
