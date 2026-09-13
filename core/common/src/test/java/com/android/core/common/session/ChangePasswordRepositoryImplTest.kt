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
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The screen talks to Core's own route since SG-4 — `PATCH api/users/me/password` — because Better
 * Auth's `change-password` resolves a session token and refuses the OAuth access token the app now
 * holds.
 *
 * The thing that has to keep holding: **a refused current password is a form error, not a session
 * expiry.** Core answers it 400 with a registry code, so it reaches the reader as the server's own
 * sentence and never sets `isUnauthorized`, which would bounce them out to login in the middle of
 * changing their password — destroying the session they still have.
 */
class ChangePasswordRepositoryImplTest {

    private val api = mockk<ChangePasswordApiService>()
    private val repository = ChangePasswordRepositoryImpl(api)

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaTypeOrNull())

    // region the refusals that belong on the screen

    @Test
    fun `a wrong current password reports the server's own message and keeps the session`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(
            400,
            errorBody(
                """{"message":"Bad Request","errors":[{"code":"E-200005","field":"_root","message":"Kata sandi saat ini salah"}]}""",
            ),
        )

        val result = repository.changePassword("salah", "BaruSekali1!")

        assertTrue(result is Resource.Error)
        assertEquals("Kata sandi saat ini salah (E-200005)", result.message)
        assertFalse(
            "a refused password must never send the reader back to login",
            (result as Resource.Error).isUnauthorized,
        )
    }

    /** The Google-only account: there is no password credential on it to change. */
    @Test
    fun `an account with no password says so, with its code`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(
            400,
            errorBody(
                """{"message":"Bad Request","errors":[{"code":"E-200006","field":"_root","message":"Akun ini tidak memiliki kata sandi"}]}""",
            ),
        )

        val result = repository.changePassword("apa pun", "BaruSekali1!")

        assertEquals("Akun ini tidak memiliki kata sandi (E-200006)", result.message)
    }

    @Test
    fun `a body the server did not word falls back to the status`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.error(500, errorBody(""))

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!")

        assertTrue(result is Resource.Error)
        assertEquals("Terjadi kesalahan: 500", result.message)
    }

    // endregion

    // region what actually reaches the server

    /**
     * Two fields and no third. Better Auth took `revokeOtherSessions` as a choice; Core's route
     * makes it the rule, and sending a flag it does not read would only suggest the app still has a
     * say in it.
     */
    @Test
    fun `the request carries the two passwords and nothing else`() = runTest {
        val body = slot<ChangePasswordRequest>()
        coEvery { api.changePassword(capture(body)) } returns Response.success(
            ChangePasswordResponse(success = true, message = ""),
        )

        repository.changePassword("LamaSekali1!", "BaruSekali1!")

        assertEquals("LamaSekali1!", body.captured.currentPassword)
        assertEquals("BaruSekali1!", body.captured.newPassword)
    }

    // endregion

    // region success and transport

    @Test
    fun `a changed password succeeds with nothing to store`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.success(
            ChangePasswordResponse(success = true, message = "Kata sandi diperbarui"),
        )

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!")

        assertTrue(result is Resource.Success)
    }

    /** A 200 the server marked unsuccessful is still a failure; the envelope, not the status, rules. */
    @Test
    fun `a 200 that says success false is an error`() = runTest {
        coEvery { api.changePassword(any()) } returns Response.success(
            ChangePasswordResponse(success = false, message = "Gagal"),
        )

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!")

        assertTrue(result is Resource.Error)
    }

    @Test
    fun `a dropped connection reads as one`() = runTest {
        coEvery { api.changePassword(any()) } throws IOException("no network")

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!")

        assertEquals("Masalah koneksi internet", result.message)
    }

    @Test
    fun `a thrown HttpException reads as a server error`() = runTest {
        coEvery { api.changePassword(any()) } throws HttpException(
            Response.error<Unit>(503, errorBody("")),
        )

        val result = repository.changePassword("LamaSekali1!", "BaruSekali1!")

        assertEquals("Terjadi kesalahan server", result.message)
    }

    // endregion
}
