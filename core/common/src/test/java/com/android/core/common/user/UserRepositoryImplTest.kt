package com.android.core.common.user

import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.session.AuthPreferences
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UpdateUserProfile
import com.android.core.common.user.model.UserType
import com.android.core.common.user.remote.UserApiService
import com.android.core.common.user.remote.dto.response.GetCurrentUserResponse
import com.android.core.common.user.remote.dto.response.GetSessionAccessResponse
import com.android.core.common.user.remote.dto.response.Profile
import com.android.core.common.user.remote.dto.response.ProfileStudent
import com.android.core.common.user.remote.dto.response.ProfileImageResponse
import com.android.core.common.user.remote.dto.response.Result
import com.android.core.common.user.remote.dto.response.ResultProfileImage
import com.android.core.common.user.remote.dto.response.SessionAccessResult
import com.android.core.common.user.remote.dto.response.User
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The current user is cached for five minutes in a `SessionScopedValue`, and every profile surface
 * in the app reads it through here. Two things follow from that and are pinned below: a cache hit
 * really does skip the round trip, and signing out really does invalidate it — the value is keyed on
 * `"${SchoolProvider.getCurrentBaseUrl()}|${AuthTokenProvider.getToken()}"`, so the token going away
 * is what stops a teacher's profile being served to the student who signs in next inside the same
 * process.
 *
 * The other half is the PATCH refusal. `/users/me` reports a validation failure with a generic
 * top-level message and the real explanation in `errors[]` as dot-paths (`profile.father.nik`); the
 * repository prefers the field message and carries the paths through so the form can point at the
 * input that was refused.
 */
class UserRepositoryImplTest {

    private val api = mockk<UserApiService>()
    private val authPreferences = mockk<AuthPreferences>(relaxed = true)
    private val repository = UserRepositoryImpl(api, authPreferences)

    /** Both providers are process-wide singletons, and the cache key is built out of them. */
    @Before
    @After
    fun resetProviders() {
        AuthTokenProvider.setToken(null)
        SchoolProvider.setCurrentBaseUrl(null)
    }

    // region getCurrentUser and its cache

    @Test
    fun `a successful read is mapped, cached and its type written to the store`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()

        val result = repository.getCurrentUser()

        assertTrue(result is Resource.Success)
        assertEquals("u1", result.data?.user?.id)
        assertEquals(UserType.STUDENT, result.data?.type)
        coVerify(exactly = 1) { authPreferences.saveUserType("STUDENT") }
    }

    @Test
    fun `a second read inside the TTL is served from memory`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()

        repository.getCurrentUser()
        val cached = repository.getCurrentUser()

        assertTrue(cached is Resource.Success)
        assertEquals("u1", cached.data?.user?.id)
        coVerify(exactly = 1) { api.getCurrentUser() }
    }

    @Test
    fun `forceRefresh goes back to the API even when the cache is warm`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()

        repository.getCurrentUser()
        repository.getCurrentUser(forceRefresh = true)

        coVerify(exactly = 2) { api.getCurrentUser() }
    }

    /**
     * Signing out nulls [AuthTokenProvider], which changes the scope the entry was stored under —
     * so the profile fetched by the previous account reads back as a miss without anybody having to
     * remember to clear this cache.
     */
    @Test
    fun `the cached profile is not served across a sign-out`() = runTest {
        SchoolProvider.setCurrentBaseUrl("https://sims.sman1samarinda.sch.id/")
        AuthTokenProvider.setToken("token-guru")
        coEvery { api.getCurrentUser() } returns studentResponse()
        repository.getCurrentUser()

        AuthTokenProvider.setToken(null)
        repository.getCurrentUser()

        coVerify(exactly = 2) { api.getCurrentUser() }
    }

    @Test
    fun `clearCache sends the next read back to the API`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()
        repository.getCurrentUser()

        repository.clearCache()
        repository.getCurrentUser()

        coVerify(exactly = 2) { api.getCurrentUser() }
    }

    /** A 2xx whose payload cannot be mapped is a parse failure, not an empty profile. */
    @Test
    fun `success with an unmappable payload is a parse error and nothing is cached`() = runTest {
        coEvery { api.getCurrentUser() } returns GetCurrentUserResponse(success = true, result = null)

        val result = repository.getCurrentUser()

        assertTrue(result is Resource.Error)
        assertEquals("Gagal memproses data", result.message)
        coVerify(exactly = 0) { authPreferences.saveUserType(any()) }

        repository.getCurrentUser()
        coVerify(exactly = 2) { api.getCurrentUser() }
    }

    @Test
    fun `success false reports the server's message, or a default when it sent none`() = runTest {
        coEvery { api.getCurrentUser() } returns
            GetCurrentUserResponse(success = false, message = "Akun dinonaktifkan")
        assertEquals("Akun dinonaktifkan", repository.getCurrentUser().message)

        coEvery { api.getCurrentUser() } returns GetCurrentUserResponse(success = false, message = null)
        assertEquals("Terjadi kesalahan tidak terduga", repository.getCurrentUser().message)
    }

    /**
     * Three attempts on `IOException` only — and note what the caller then gets. There is no
     * `catch (IOException)` here, so a genuinely offline read is reported with the raw exception
     * message and `isOffline = false`, unlike `AuthRepositoryImpl.getSession`,
     * `UploadRepositoryImpl` and `AssetUrlResolverImpl`, which all translate it. Pinned as the
     * asymmetry it is rather than corrected here.
     */
    @Test
    fun `an offline read is retried three times and then reported raw, without the offline flag`() = runTest {
        coEvery { api.getCurrentUser() } throws IOException("Unable to resolve host")

        val result = repository.getCurrentUser()

        assertTrue(result is Resource.Error)
        assertEquals("Unable to resolve host", result.message)
        assertFalse((result as Resource.Error).isOffline)
        coVerify(exactly = 3) { api.getCurrentUser() }
    }

    @Test
    fun `a connection that comes back on the second attempt is never reported`() = runTest {
        coEvery { api.getCurrentUser() } throws IOException("connection reset") andThen studentResponse()

        val result = repository.getCurrentUser()

        assertTrue(result is Resource.Success)
        coVerify(exactly = 2) { api.getCurrentUser() }
    }

    /** Only `IOException` is retried; anything else is a bug or a refusal and is reported at once. */
    @Test
    fun `a non-network failure is not retried`() = runTest {
        coEvery { api.getCurrentUser() } throws IllegalStateException("malformed JSON")

        val result = repository.getCurrentUser()

        assertTrue(result is Resource.Error)
        assertEquals("malformed JSON", result.message)
        coVerify(exactly = 1) { api.getCurrentUser() }
    }

    // endregion

    // region updateCurrentUser and the backend refusal

    @Test
    fun `a successful PATCH replaces what the cache serves`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse(name = "Ani")
        coEvery { api.updateCurrentUser(any()) } returns studentResponse(name = "Ani Lestari")
        repository.getCurrentUser()

        val updated = repository.updateCurrentUser(
            UpdateCurrentUserRequest(type = UserType.STUDENT, profile = UpdateUserProfile.Student(phone = "0812345678")),
        )
        val readBack = repository.getCurrentUser()

        assertTrue(updated is Resource.Success)
        assertEquals("Ani Lestari", updated.data?.user?.name)
        assertEquals("Ani Lestari", readBack.data?.user?.name)
        coVerify(exactly = 1) { api.getCurrentUser() }
    }

    /**
     * The envelope's own `message` is the generic "invalid request parameters or request body"; the
     * field message is the one already written in Indonesian for the reader, so it wins. The
     * dot-path travels alongside it so the form can highlight the input.
     */
    @Test
    fun `a validation refusal reports the field message and carries the dot-path`() = runTest {
        coEvery { api.updateCurrentUser(any()) } throws httpException(
            400,
            """
            {
              "success": false,
              "message": "invalid request parameters or request body",
              "errors": [
                {"code":"E-100021","field":"profile.father.nik","message":"NIK ayah harus 16 digit"},
                {"code":"E-100021","field":"profile.phone","message":"Nomor telepon tidak valid"}
              ]
            }
            """.trimIndent(),
        )

        val result = repository.updateCurrentUser(UpdateCurrentUserRequest(type = UserType.STUDENT))

        assertTrue(result is Resource.Error)
        assertEquals("NIK ayah harus 16 digit (E-100021)", result.message)
        val fieldErrors = (result as Resource.Error).fieldErrors
        assertEquals(listOf("profile.father.nik", "profile.phone"), fieldErrors.map { it.field })
        assertEquals("NIK ayah harus 16 digit (E-100021)", fieldErrors.first().message)
        assertFalse(result.isUnauthorized)
    }

    @Test
    fun `a refusal with only a root error reports that instead`() = runTest {
        coEvery { api.updateCurrentUser(any()) } throws httpException(
            422,
            """{"message":"Unprocessable Entity","errors":[{"code":"E-100030","field":"_root","message":"Profil dikunci oleh admin"}]}""",
        )

        val result = repository.updateCurrentUser(UpdateCurrentUserRequest(type = UserType.STUDENT))

        assertEquals("Profil dikunci oleh admin (E-100030)", result.message)
        assertTrue((result as Resource.Error).fieldErrors.isEmpty())
    }

    @Test
    fun `a refusal with nothing readable at all still says something`() = runTest {
        coEvery { api.updateCurrentUser(any()) } throws httpException(500, "<html>500</html>")

        assertEquals("Terjadi kesalahan tidak terduga", repository.updateCurrentUser(UpdateCurrentUserRequest()).message)
    }

    /** The one status that does mean the session is gone. Nothing else on this path sets the flag. */
    @Test
    fun `only a 401 marks the session as gone`() = runTest {
        coEvery { api.updateCurrentUser(any()) } throws httpException(401, """{"message":"Unauthorized"}""")
        val unauthorized = repository.updateCurrentUser(UpdateCurrentUserRequest())
        assertTrue((unauthorized as Resource.Error).isUnauthorized)
        assertEquals("Unauthorized", unauthorized.message)

        listOf(400, 403, 422, 500).forEach { code ->
            coEvery { api.updateCurrentUser(any()) } throws httpException(code, """{"message":"Ditolak"}""")

            val result = repository.updateCurrentUser(UpdateCurrentUserRequest())

            assertFalse("HTTP $code must not log the reader out", (result as Resource.Error).isUnauthorized)
        }
    }

    @Test
    fun `a 2xx PATCH that reports failure or an unmappable payload is refused`() = runTest {
        coEvery { api.updateCurrentUser(any()) } returns
            GetCurrentUserResponse(success = false, message = "Perubahan ditolak")
        assertEquals("Perubahan ditolak", repository.updateCurrentUser(UpdateCurrentUserRequest()).message)

        coEvery { api.updateCurrentUser(any()) } returns GetCurrentUserResponse(success = true, result = null)
        assertEquals("Gagal memproses data", repository.updateCurrentUser(UpdateCurrentUserRequest()).message)
    }

    @Test
    fun `a PATCH that throws something other than an HttpException keeps its own message`() = runTest {
        coEvery { api.updateCurrentUser(any()) } throws IOException("connection reset")

        val result = repository.updateCurrentUser(UpdateCurrentUserRequest())

        assertTrue(result is Resource.Error)
        assertEquals("connection reset", result.message)
        assertTrue((result as Resource.Error).fieldErrors.isEmpty())
    }

    // endregion

    // region uploadImage

    @Test
    fun `the image travels as a multipart part named image, under the filename given`() = runTest {
        val part = slot<MultipartBody.Part>()
        coEvery { api.uploadImage(capture(part)) } returns
            ProfileImageResponse(success = true, result = ResultProfileImage(image = "core/avatars/u1.jpg"))

        val result = repository.uploadImage(byteArrayOf(1, 2, 3), "profile_image.jpg")

        assertTrue(result is Resource.Success)
        assertEquals("core/avatars/u1.jpg", result.data?.uploadImage)
        val disposition = part.captured.headers?.get("Content-Disposition")
        assertTrue(disposition, disposition?.contains("name=\"image\"") == true)
        assertTrue(disposition, disposition?.contains("filename=\"profile_image.jpg\"") == true)
        assertEquals("image/jpeg", part.captured.body.contentType().toString())
    }

    /**
     * The new avatar is not in the cached profile, so the cache has to go — otherwise the header
     * keeps showing the old picture for up to five minutes after the upload the reader just watched
     * finish.
     */
    @Test
    fun `a successful upload drops the cached profile`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()
        coEvery { api.uploadImage(any()) } returns
            ProfileImageResponse(success = true, result = ResultProfileImage(image = "core/avatars/u1.jpg"))
        repository.getCurrentUser()

        repository.uploadImage(byteArrayOf(1, 2, 3), "profile_image.jpg")
        repository.getCurrentUser()

        coVerify(exactly = 2) { api.getCurrentUser() }
    }

    @Test
    fun `an upload whose payload cannot be mapped is a parse error and keeps the cache`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()
        coEvery { api.uploadImage(any()) } returns ProfileImageResponse(success = true, result = null)
        repository.getCurrentUser()

        val result = repository.uploadImage(byteArrayOf(1), "profile_image.jpg")
        repository.getCurrentUser()

        assertTrue(result is Resource.Error)
        assertEquals("Gagal memproses data", result.message)
        coVerify(exactly = 1) { api.getCurrentUser() }
    }

    @Test
    fun `an upload that reports failure uses the server's message, or a default`() = runTest {
        coEvery { api.uploadImage(any()) } returns
            ProfileImageResponse(success = false, message = "Format tidak didukung")
        assertEquals("Format tidak didukung", repository.uploadImage(byteArrayOf(1), "a.jpg").message)

        coEvery { api.uploadImage(any()) } returns ProfileImageResponse(success = false, message = null)
        assertEquals("Gagal mengunggah gambar", repository.uploadImage(byteArrayOf(1), "a.jpg").message)
    }

    /**
     * The upload path reads the status out of the exception *message* rather than off an
     * `HttpException`, because a multipart failure reaches here in several shapes. Each rung is
     * pinned so a copy change on one does not silently take another with it.
     */
    @Test
    fun `the upload failure ladder maps each status to its own copy`() = runTest {
        mapOf(
            "HTTP 400 Bad Request" to "Format file tidak valid",
            "HTTP 401 Unauthorized" to "Sesi telah berakhir, silakan login kembali",
            "HTTP 403 Forbidden" to "Akses ditolak, silakan login kembali",
            "HTTP 500 Internal Server Error" to "Terjadi kesalahan server",
            "Read timeout" to "Koneksi timeout, coba lagi",
            "Sesuatu yang lain" to "Sesuatu yang lain",
        ).forEach { (thrown, expected) ->
            coEvery { api.uploadImage(any()) } throws IllegalStateException(thrown)

            assertEquals(thrown, expected, repository.uploadImage(byteArrayOf(1), "a.jpg").message)
        }
    }

    @Test
    fun `an upload failure with no message at all falls back to the upload copy`() = runTest {
        coEvery { api.uploadImage(any()) } throws IllegalStateException()

        assertEquals("Gagal mengunggah gambar", repository.uploadImage(byteArrayOf(1), "a.jpg").message)
    }

    // endregion

    // region getSessionAccess

    /**
     * Never cached, and read past the profile cache on purpose: `SyncSessionUseCase` asks it to
     * notice a role change made on the web, and a five-minute-old answer would defeat that.
     */
    @Test
    fun `every access read goes to the server, even inside the profile TTL`() = runTest {
        coEvery { api.getCurrentUser() } returns studentResponse()
        coEvery { api.getSessionAccess() } returns accessResponse()

        repository.getCurrentUser()
        val first = repository.getSessionAccess()
        val second = repository.getSessionAccess()

        assertTrue(first is Resource.Success)
        assertEquals(listOf("submit:letter", "read:schedule"), second.data?.permissions)
        coVerify(exactly = 2) { api.getSessionAccess() }
    }

    @Test
    fun `an access read that cannot be mapped or reports failure is refused`() = runTest {
        coEvery { api.getSessionAccess() } returns GetSessionAccessResponse(success = true, result = null)
        assertEquals("Gagal memproses data", repository.getSessionAccess().message)

        coEvery { api.getSessionAccess() } returns GetSessionAccessResponse(success = false, message = "Unable to authenticate you.")
        assertEquals("Unable to authenticate you.", repository.getSessionAccess().message)
    }

    @Test
    fun `an offline access read is retried like the profile read`() = runTest {
        coEvery { api.getSessionAccess() } throws IOException("connection reset") andThen accessResponse()

        val result = repository.getSessionAccess()

        assertTrue(result is Resource.Success)
        coVerify(exactly = 2) { api.getSessionAccess() }
    }

    // endregion

    // region getUserType

    @Test
    fun `the stored type is read back, and anything unrecognised is GENERAL`() = runTest {
        coEvery { authPreferences.getUserType() } returns "TEACHER"
        assertEquals(UserType.TEACHER, repository.getUserType())

        coEvery { authPreferences.getUserType() } returns "student"
        assertEquals(UserType.STUDENT, repository.getUserType())

        coEvery { authPreferences.getUserType() } returns "ALUMNI"
        assertEquals(UserType.GENERAL, repository.getUserType())

        coEvery { authPreferences.getUserType() } returns null
        assertEquals(UserType.GENERAL, repository.getUserType())
    }

    // endregion

    private fun studentResponse(name: String = "Ani") = GetCurrentUserResponse(
        success = true,
        result = Result(
            type = "STUDENT",
            user = User(id = "u1", name = name, email = "ani@sman1samarinda.sch.id"),
            profile = Profile.Student(ProfileStudent(id = "s1", userId = "u1")),
        ),
    )

    private fun accessResponse() = GetSessionAccessResponse(
        success = true,
        result = SessionAccessResult(
            roles = listOf("Siswa"),
            permissions = listOf("submit:letter", "read:schedule"),
            isHomeroomTeacher = false,
        ),
    )

    private fun httpException(code: Int, body: String) = HttpException(
        Response.error<Any>(code, body.toResponseBody("application/json".toMediaTypeOrNull())),
    )
}
