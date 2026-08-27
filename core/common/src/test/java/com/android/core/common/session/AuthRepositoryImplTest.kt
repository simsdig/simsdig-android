package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.session.remote.AuthApiService
import com.android.core.common.session.remote.dto.request.SignOutRequest
import com.android.core.common.session.remote.dto.response.Session
import com.android.core.common.session.remote.dto.response.SessionResponse
import com.android.core.common.session.remote.dto.response.SignOutResponse
import com.android.core.common.session.remote.dto.response.UserAuth
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * `GET /api/auth/get-session` is what the splash screen decides on, so what it *refuses* matters as
 * much as what it returns: a wrong answer either strands a signed-in reader at the login screen or
 * lets a dead session through into the app.
 *
 * The asymmetry worth knowing is that a missing `user` is refused while a missing `session` is not —
 * the token the app actually uses is already on disk by this point, and the payload is read for the
 * identity, so [com.android.core.common.session.mapper.AuthMapper] legitimately answers with a null
 * `session`.
 */
class AuthRepositoryImplTest {

    private val api = mockk<AuthApiService>()
    private val repository = AuthRepositoryImpl(api)

    // region getSession

    @Test
    fun `a session with both halves comes back mapped`() = runTest {
        coEvery { api.getSession() } returns Response.success(
            SessionResponse(
                session = Session(id = "s1", userId = "u1", token = "bearer-123"),
                user = UserAuth(id = "u1", name = "Budi", permissions = listOf("manage:all")),
            ),
        )

        val result = repository.getSession()

        assertTrue(result is Resource.Success)
        assertEquals("s1", result.data?.session?.id)
        assertEquals("bearer-123", result.data?.session?.token)
        assertEquals("Budi", result.data?.user?.name)
    }

    /**
     * A null `session` is *not* refused. By the time this call is made the bearer token is already
     * on disk, and the payload is read for the identity — so the shape the mapper produces here is
     * legitimate rather than a parse failure.
     */
    @Test
    fun `a payload carrying only the user is a success, not a missing-session error`() = runTest {
        coEvery { api.getSession() } returns Response.success(
            SessionResponse(session = null, user = UserAuth(id = "u1", name = "Budi")),
        )

        val result = repository.getSession()

        assertTrue(result is Resource.Success)
        assertNull(result.data?.session)
        assertEquals("u1", result.data?.user?.id)
    }

    @Test
    fun `a payload with no user at all is refused`() = runTest {
        coEvery { api.getSession() } returns Response.success(
            SessionResponse(session = Session(id = "s1"), user = null),
        )

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("Data sesi tidak ditemukan", result.message)
    }

    @Test
    fun `an empty 2xx body is refused with its own message`() = runTest {
        coEvery { api.getSession() } returns Response.success<SessionResponse>(null)

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("Data tidak ditemukan", result.message)
    }

    /**
     * A non-2xx goes through the shared envelope reader, so the reader sees the server's own copy
     * with its registry code appended rather than a status number.
     */
    @Test
    fun `a non-2xx reports the server's own message with its code`() = runTest {
        coEvery { api.getSession() } returns Response.error(
            401,
            """{"message":"Unauthorized","errors":[{"code":"E-100003","field":"_root","message":"Sesi Anda telah berakhir"}]}"""
                .toResponseBody("application/json".toMediaTypeOrNull()),
        )

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("Sesi Anda telah berakhir (E-100003)", result.message)
    }

    @Test
    fun `a non-2xx whose body says nothing falls back to the status`() = runTest {
        coEvery { api.getSession() } returns Response.error(
            503,
            "<html>502 Bad Gateway</html>".toResponseBody("text/html".toMediaTypeOrNull()),
        )

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("Terjadi kesalahan: 503", result.message)
    }

    /**
     * Three attempts total, on `IOException` only — the splash screen is exactly where a phone is
     * still attaching to the network, and one dropped packet should not send a signed-in reader
     * back to login.
     */
    @Test
    fun `a dropped connection is retried three times before it is reported`() = runTest {
        coEvery { api.getSession() } throws IOException("connection reset")

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
        coVerify(exactly = 3) { api.getSession() }
    }

    @Test
    fun `a connection that comes back on the second attempt is not reported at all`() = runTest {
        coEvery { api.getSession() } throws IOException("connection reset") andThen
            Response.success(SessionResponse(user = UserAuth(id = "u1", name = "Budi")))

        val result = repository.getSession()

        assertTrue(result is Resource.Success)
        assertEquals("Budi", result.data?.user?.name)
        coVerify(exactly = 2) { api.getSession() }
    }

    @Test
    fun `an HttpException is a server error and is never retried`() = runTest {
        coEvery { api.getSession() } throws HttpException(
            Response.error<Any>(500, "".toResponseBody(null)),
        )

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("Terjadi kesalahan server", result.message)
        coVerify(exactly = 1) { api.getSession() }
    }

    @Test
    fun `anything else is reported with its own message`() = runTest {
        coEvery { api.getSession() } throws IllegalStateException("malformed JSON")

        val result = repository.getSession()

        assertTrue(result is Resource.Error)
        assertEquals("malformed JSON", result.message)
        coVerify(exactly = 1) { api.getSession() }
    }

    // endregion

    // region signOut

    /**
     * The flag is the whole request body, and it decides whether the backend treats the sign-out as
     * a clean one or as an abandoned session — so it has to travel, not merely be accepted.
     */
    @Test
    fun `the success flag travels in the request body, either way round`() = runTest {
        val body = slot<SignOutRequest>()
        coEvery { api.signOut(capture(body)) } returns Response.success(SignOutResponse(success = true))

        repository.signOut(success = true)
        assertEquals(true, body.captured.success)

        repository.signOut(success = false)
        assertEquals(false, body.captured.success)
    }

    @Test
    fun `a 2xx that reports success is a success`() = runTest {
        coEvery { api.signOut(any()) } returns Response.success(SignOutResponse(success = true))

        val result = repository.signOut(success = true)

        assertTrue(result is Resource.Success)
        assertEquals(true, result.data)
    }

    /**
     * A 2xx is not the same thing as a sign-out. The backend answers 200 with `success: false` when
     * it could not revoke the session, and treating that as done would leave a live session behind
     * on a device the reader believes they signed out of.
     */
    @Test
    fun `a 2xx that reports failure is refused, not celebrated`() = runTest {
        coEvery { api.signOut(any()) } returns Response.success(SignOutResponse(success = false))

        val result = repository.signOut(success = true)

        assertTrue(result is Resource.Error)
        assertEquals("Gagal keluar, coba lagi", result.message)
    }

    @Test
    fun `a 2xx with no body at all is refused`() = runTest {
        coEvery { api.signOut(any()) } returns Response.success<SignOutResponse>(null)

        val result = repository.signOut(success = true)

        assertTrue(result is Resource.Error)
        assertEquals("Data tidak ditemukan", result.message)
    }

    @Test
    fun `a non-2xx sign-out reports the server's own message`() = runTest {
        coEvery { api.signOut(any()) } returns Response.error(
            400,
            """{"message":"Bad Request","errors":[{"code":"E-100001","field":"_root","message":"Sesi tidak dikenal"}]}"""
                .toResponseBody("application/json".toMediaTypeOrNull()),
        )

        val result = repository.signOut(success = true)

        assertTrue(result is Resource.Error)
        assertEquals("Sesi tidak dikenal (E-100001)", result.message)
    }

    /** Unlike `getSession`, sign-out is not retried — there is no backoff wrapping this call. */
    @Test
    fun `a dropped connection on sign-out is reported on the first attempt`() = runTest {
        coEvery { api.signOut(any()) } throws IOException("connection reset")

        val result = repository.signOut(success = true)

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
        coVerify(exactly = 1) { api.signOut(any()) }
    }

    @Test
    fun `an HttpException on sign-out is a server error, anything else keeps its message`() = runTest {
        coEvery { api.signOut(any()) } throws HttpException(Response.error<Any>(502, "".toResponseBody(null)))
        assertEquals("Terjadi kesalahan server", repository.signOut(success = true).message)

        coEvery { api.signOut(any()) } throws IllegalStateException("malformed JSON")
        assertEquals("malformed JSON", repository.signOut(success = true).message)
    }

    // endregion
}
