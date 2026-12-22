package com.android.feature.violation.data.repository

import com.android.core.common.Resource
import com.android.feature.violation.data.remote.ViolationApiService
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.errorBody
import com.android.feature.violation.ownPointsResponse
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class OwnPointsRepositoryTest {

    private val api = mockk<ViolationApiService>()
    private val repository = ViolationRepositoryImpl(api)

    private fun <T> failed(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    @Test
    fun `a student's total comes back as Core sent it`() = runTest {
        coEvery { api.getOwnPoints() } returns Response.success(ownPointsResponse())

        val result = repository.getOwnPoints() as Resource.Success

        assertEquals(OwnViolationPoints(totalPoints = 25, limit = 100), result.data)
    }

    @Test
    fun `an account without a student record is an empty answer, not a failure`() = runTest {
        coEvery { api.getOwnPoints() } returns
            failed(403, errorBody("E-540015", "root", "Poin pelanggaran hanya tersedia untuk akun siswa"))

        val result = repository.getOwnPoints()

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }

    @Test
    fun `any other refusal stays an error`() = runTest {
        coEvery { api.getOwnPoints() } returns failed(403, errorBody("E-100003", "root", "Akses ditolak"))

        val error = repository.getOwnPoints() as Resource.Error

        assertEquals("E-100003", error.code)
    }

    @Test
    fun `a body without a total is a parse error rather than a clean record`() = runTest {
        coEvery { api.getOwnPoints() } returns
            Response.success(ownPointsResponse("""{"success":true,"message":"OK.","result":{"limit":100}}"""))

        val error = repository.getOwnPoints() as Resource.Error

        assertEquals(ViolationErrors.PARSE_ERROR, error.message)
    }

    @Test
    fun `losing the connection is reported as offline`() = runTest {
        coEvery { api.getOwnPoints() } throws IOException("offline")

        val error = repository.getOwnPoints() as Resource.Error

        assertTrue(error.isOffline)
    }
}
