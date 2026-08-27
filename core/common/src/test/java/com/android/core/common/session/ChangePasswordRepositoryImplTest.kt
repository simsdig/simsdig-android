package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.remote.ChangePasswordApiService
import com.android.core.common.session.remote.dto.request.ChangePasswordRequest
import com.android.core.common.session.remote.dto.response.ChangePasswordResponse
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The one thing that has to hold here: **a 401 from this endpoint is a domain error, not session
 * expiry.**
 *
 * `POST /api/auth/change-password` answers 401 when the *current password* is wrong, and Better Auth
 * uses the same status for "no credential" on an account that signs in with Google. Both are things
 * the reader can fix on the screen they are already on. Everything under `api/auth` is excluded from
 * `TokenAuthenticator` and `ApiErrorInterceptor` in `:core:network` for exactly this reason, and the
 * repository completes the arrangement by never setting `isUnauthorized` — which would bounce the
 * reader out to login in the middle of changing their password, destroying the session they still
 * have.
 */
class ChangePasswordRepositoryImplTest {

    private val api = mockk<ChangePasswordApiService>()
    private val repository = ChangePasswordRepositoryImpl(api)

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaTypeOrNull())

    // region the 401 that is not a session expiry

    @Test
    fun `a 401 reports the server's own message and never flags the session as expired`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(
            401,
            errorBody(
                """{"message":"Unauthorized","errors":[{"code":"E-100011","field":"_root","message":"Kata sandi saat ini salah"}]}""",
            ),
        )

        val result = repository.changePassword("salah", "BaruSekali1!", revokeOtherSessions = false)

        assertTrue(result is Resource.Error)
        assertEquals("Kata sandi saat ini salah (E-100011)", result.message)
        assertFalse("a 401 here must never send the reader back to login", (result as Resource.Error).isUnauthorized)
    }

    /**
     * The Google-only account case: the server says there is no password credential to change. The
     * default copy would have been actively wrong, so the server's wording wins whenever there is
     * one.
     */
    @Test
    fun `a 401 that says something other than wrong password says that instead`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(
            401,
            errorBody("""{"message":"No credential found for this account"}"""),
        )

        val result = repository.changePassword("apa pun", "BaruSekali1!", revokeOtherSessions = false)

        assertEquals("No credential found for this account", result.message)
        assertFalse((result as Resource.Error).isUnauthorized)
    }

    /**
     * The fallback only applies when the body says nothing usable — an HTML page from a proxy, or an
     * empty response — because at that point "the current password is wrong" is the likeliest thing
     * a 401 here means.
     */
    @Test
    fun `a 401 whose body will not parse falls back to the wrong-password copy`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(
            401,
            errorBody("<html><body>401 Unauthorized</body></html>"),
        )

        val result = repository.changePassword("salah", "BaruSekali1!", revokeOtherSessions = false)

        assertEquals("Kata sandi lama salah", result.message)
        assertFalse((result as Resource.Error).isUnauthorized)
    }

    @Test
    fun `a 401 with an empty body falls back the same way`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(401, errorBody(""))

        assertEquals("Kata sandi lama salah", repository.changePassword("a", "b", false).message)
    }

    // endregion

    // region the other refusals

    @Test
    fun `a validation refusal reports the field message the server sent`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(
            400,
            errorBody(
                """{"message":"Bad Request","errors":[{"code":"E-100021","field":"newPassword","message":"Kata sandi baru minimal 8 karakter"}]}""",
            ),
        )

        val result = repository.changePassword("LamaSekali1!", "abc", revokeOtherSessions = false)

        assertTrue(result is Resource.Error)
        assertEquals("Kata sandi baru minimal 8 karakter (E-100021)", result.message)
        assertFalse((result as Resource.Error).isUnauthorized)
    }

    @Test
    fun `a refusal with nothing to read falls back to the status`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(500, errorBody(""))

        assertEquals("Terjadi kesalahan: 500", repository.changePassword("a", "b", false).message)
    }

    // endregion

    // region the request

    @Test
    fun `both passwords and the revoke flag reach the request body`() = runTest {
        val body = slot<ChangePasswordRequest>()
        coEvery { api.changePassword(capture(body)) } returns
            Response.success(ChangePasswordResponse(token = null))

        repository.changePassword("LamaSekali1!", "BaruSekali1!", revokeOtherSessions = true)

        assertEquals("LamaSekali1!", body.captured.currentPassword)
        assertEquals("BaruSekali1!", body.captured.newPassword)
        assertTrue("keluar dari perangkat lain has to reach the backend", body.captured.revokeOtherSessions)

        repository.changePassword("LamaSekali1!", "BaruSekali1!", revokeOtherSessions = false)

        assertFalse(body.captured.revokeOtherSessions)
    }

    // endregion

    // region success

    /**
     * The backend rotates the bearer token when other sessions are revoked, and the caller has to
     * store the new one or the very next request 401s on a session it just invalidated itself.
     */
    @Test
    fun `a rotated token is handed back so the caller can store it`() = runTest {
        coEvery { api.changePassword(any()) } returns
            Response.success(ChangePasswordResponse(token = "bearer-rotated"))

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!", revokeOtherSessions = true)

        assertTrue(result is Resource.Success)
        assertEquals("bearer-rotated", result.data)
    }

    /** When the token did not rotate the success carries a null, which is not a failure. */
    @Test
    fun `a success with no new token is still a success`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.success(ChangePasswordResponse(token = null))

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!", revokeOtherSessions = false)

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }

    /** And a 2xx with no body at all is a success too — the password did change. */
    @Test
    fun `a 2xx with an empty body is a success carrying no token`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.success<ChangePasswordResponse>(null)

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!", revokeOtherSessions = false)

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }

    // endregion

    // region transport failures

    @Test
    fun `a dropped connection is a connection error, and a thrown HttpException a server one`() = runTest {
        coEvery { api.changePassword(any()) } throws IOException("connection reset")
        assertEquals("Masalah koneksi internet", repository.changePassword("a", "b", false).message)

        coEvery { api.changePassword(any()) } throws HttpException(Response.error<Any>(502, errorBody("")))
        assertEquals("Terjadi kesalahan server", repository.changePassword("a", "b", false).message)

        coEvery { api.changePassword(any()) } throws IllegalStateException("malformed JSON")
        assertEquals("malformed JSON", repository.changePassword("a", "b", false).message)

        coEvery { api.changePassword(any()) } throws IllegalStateException()
        assertEquals("Terjadi kesalahan tidak terduga", repository.changePassword("a", "b", false).message)
    }

    /** Not even a transport failure sets the flag — nothing on this path may log the reader out. */
    @Test
    fun `no failure path on this endpoint ever sets isUnauthorized`() = runTest {
        val failures = listOf<() -> Unit>(
            { coEvery { api.changePassword(any()) } returns Response.error(401, errorBody("")) },
            { coEvery { api.changePassword(any()) } returns Response.error(403, errorBody("")) },
            { coEvery { api.changePassword(any()) } returns Response.error(500, errorBody("")) },
            { coEvery { api.changePassword(any()) } throws IOException("connection reset") },
        )

        failures.forEach { arrange ->
            arrange()

            val result = repository.changePassword("a", "b", false)

            assertTrue(result is Resource.Error)
            assertFalse((result as Resource.Error).isUnauthorized)
        }
    }

    // endregion
}
