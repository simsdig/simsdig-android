package com.android.feature.profile.data.repository

import com.android.core.common.Resource
import com.android.feature.profile.data.remote.AccountSecurityApiService
import com.android.feature.profile.data.remote.dto.ActiveSessionDto
import com.android.feature.profile.data.remote.dto.ActiveSessionListResponse
import com.android.feature.profile.data.remote.dto.LoginHistoryEntryDto
import com.android.feature.profile.data.remote.dto.LoginHistoryListResponse
import com.android.feature.profile.data.remote.dto.PasskeyDto
import com.android.feature.profile.data.remote.dto.PasskeyResponse
import com.android.feature.profile.data.remote.dto.RenamePasskeyRequest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class AccountSecurityRepositoryImplTest {

    private val api = mockk<AccountSecurityApiService>()
    private val repository = AccountSecurityRepositoryImpl(api)

    private fun <T> error(code: Int, body: String = "") =
        Response.error<T>(code, body.toResponseBody("application/json".toMediaType()))

    @Test
    fun `the sessions list reads through to the domain`() = runTest {
        coEvery { api.getSessions() } returns Response.success(
            ActiveSessionListResponse(
                success = true,
                result = listOf(ActiveSessionDto(id = "s-1", current = true, createdAt = "2026-10-18T00:00:00Z")),
            ),
        )

        val result = repository.getSessions().last()

        assertEquals(listOf("s-1"), (result as Resource.Success).data?.map { it.id })
    }

    /** A school whose server predates SG-6 answers 404 for the route: the section is hidden, not empty. */
    @Test
    fun `a passkey route the server does not have yet answers null, not an error`() = runTest {
        coEvery { api.getPasskeys() } returns error(404, "<html>Not Found</html>")

        val result = repository.getPasskeys().last()

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }

    @Test
    fun `a linked-accounts route the server does not have yet answers null too`() = runTest {
        coEvery { api.getLinkedAccounts() } returns error(404)

        val result = repository.getLinkedAccounts().last()

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }

    @Test
    fun `a refused session list carries the server's message and its code`() = runTest {
        coEvery { api.getSessions() } returns error(
            403,
            """{"success":false,"message":"Ganti kata sandi dulu","errors":[{"code":"E-500005","message":"Ganti kata sandi dulu"}]}""",
        )

        val result = repository.getSessions().last()

        val message = (result as Resource.Error).message.orEmpty()
        assertTrue(message, message.contains("E-500005"))
    }

    @Test
    fun `a 404 on the sessions list is a failure, since that route is the screen itself`() = runTest {
        coEvery { api.getSessions() } returns error(404)

        assertTrue(repository.getSessions().last() is Resource.Error)
    }

    @Test
    fun `a dropped connection is reported as offline after the retries`() = runTest {
        coEvery { api.getSessions() } throws IOException("reset")

        val result = repository.getSessions().last()

        assertTrue((result as Resource.Error).isOffline)
        coVerify(exactly = 3) { api.getSessions() }
    }

    @Test
    fun `a revoke is sent once, never retried`() = runTest {
        coEvery { api.revokeSession("s-2") } throws IOException("reset")

        val result = repository.revokeSession("s-2").last()

        assertTrue((result as Resource.Error).isOffline)
        coVerify(exactly = 1) { api.revokeSession("s-2") }
    }

    @Test
    fun `a revoke the server answered 204 succeeds with no body`() = runTest {
        coEvery { api.revokeSession("s-2") } returns Response.success(204, Unit)

        assertTrue(repository.revokeSession("s-2").last() is Resource.Success)
    }

    @Test
    fun `a rename answers the row the server stored`() = runTest {
        coEvery { api.renamePasskey("pk-1", RenamePasskeyRequest("HP Budi")) } returns Response.success(
            PasskeyResponse(success = true, result = PasskeyDto(id = "pk-1", name = "HP Budi", createdAt = "2026-10-01T00:00:00Z")),
        )

        val result = repository.renamePasskey("pk-1", "HP Budi").last()

        assertEquals("HP Budi", (result as Resource.Success).data?.name)
    }

    @Test
    fun `a rename the server stored without a readable row is still a success`() = runTest {
        coEvery { api.renamePasskey(any(), any()) } returns Response.success(PasskeyResponse(success = true, result = null))

        val result = repository.renamePasskey("pk-1", "HP Budi").last()

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }

    @Test
    fun `a refused rename is a failure`() = runTest {
        coEvery { api.renamePasskey(any(), any()) } returns error(400, """{"success":false,"message":"Nama terlalu panjang"}""")

        assertTrue(repository.renamePasskey("pk-1", "x").last() is Resource.Error)
    }

    @Test
    fun `a history page without a total counts only what it holds`() = runTest {
        coEvery { api.getLoginHistory(1, 20) } returns Response.success(
            LoginHistoryListResponse(
                success = true,
                result = listOf(LoginHistoryEntryDto(id = "h-1", timestamp = "2026-10-18T00:00:00Z")),
            ),
        )

        val page = (repository.getLoginHistory(page = 1, limit = 20).last() as Resource.Success).data

        assertEquals(1, page?.total)
    }

    @Test
    fun `a history page counts the rows the server sent, also the ones the mapper dropped`() = runTest {
        coEvery { api.getLoginHistory(2, 20) } returns Response.success(
            LoginHistoryListResponse(
                success = true,
                result = listOf(LoginHistoryEntryDto(id = "h-1", timestamp = null), LoginHistoryEntryDto(id = null)),
            ),
        )

        val page = (repository.getLoginHistory(page = 2, limit = 20).last() as Resource.Success).data

        assertEquals(0, page?.entries?.size)
        assertEquals(2, page?.fetched)
    }
}
