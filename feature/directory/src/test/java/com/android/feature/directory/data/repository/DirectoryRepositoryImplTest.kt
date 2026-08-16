package com.android.feature.directory.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.feature.directory.data.remote.DirectoryApiService
import com.android.feature.directory.data.remote.dto.DirectoryAccountDto
import com.android.feature.directory.data.remote.dto.DirectoryListResponse
import com.android.feature.directory.data.remote.dto.DirectoryMeta
import com.android.feature.directory.data.remote.dto.DirectoryObjectResponse
import com.android.feature.directory.data.remote.dto.DirectoryPersonnelDto
import com.android.feature.directory.data.remote.dto.DirectoryRoleDto
import com.android.feature.directory.data.remote.dto.DirectoryStudentDto
import com.android.feature.directory.data.remote.dto.DirectoryUserDetailDto
import com.android.feature.directory.data.remote.dto.DirectoryUserDto
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPage
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DirectoryRepositoryImplTest {

    private val api = mockk<DirectoryApiService>()
    private val gson = Gson()
    private val repository = DirectoryRepositoryImpl(api, gson)

    // ---- getPeople ----

    @Test
    fun `a student page is loaded then delivered`() = runTest {
        coEvery { api.getStudents(any(), any(), any(), any(), any(), any()) } returns Response.success(
            DirectoryListResponse(
                result = listOf(DirectoryStudentDto(id = "stu-1", user = DirectoryUserDto(name = "Budi"))),
                meta = DirectoryMeta(page = 1, limit = 25, total = 40),
            ),
        )

        val emissions = repository.getPeople(DirectoryKind.STUDENT, page = 1, limit = 25).emissions()

        assertTrue("a reader must see the spinner before the rows", emissions.first() is Resource.Loading)
        val page = (emissions.last() as Resource.Success).data!!
        assertEquals(listOf("stu-1"), page.people.map { it.id })
        assertEquals(40, page.total)
        assertTrue(page.hasMore)
    }

    @Test
    fun `each kind is read from its own endpoint`() = runTest {
        coEvery { api.getTeachers(any(), any(), any(), any(), any(), any(), any()) } returns
            Response.success(DirectoryListResponse(result = listOf(DirectoryPersonnelDto(id = "tea-1"))))
        coEvery { api.getStaff(any(), any(), any(), any(), any(), any(), any()) } returns
            Response.success(DirectoryListResponse(result = listOf(DirectoryPersonnelDto(id = "sta-1"))))

        val teachers = repository.getPeople(DirectoryKind.TEACHER, 1, 25).success()
        val staff = repository.getPeople(DirectoryKind.STAFF, 1, 25).success()

        assertEquals(listOf("tea-1"), teachers.people.map { it.id })
        assertEquals(listOf("sta-1"), staff.people.map { it.id })
    }

    @Test
    fun `blank filters are dropped rather than sent as empty strings`() = runTest {
        coEvery { api.getTeachers(any(), any(), any(), any(), any(), any(), any()) } returns
            Response.success(DirectoryListResponse(result = emptyList<DirectoryPersonnelDto>()))

        repository.getPeople(
            kind = DirectoryKind.TEACHER,
            page = 1,
            limit = 25,
            search = "   ",
            gender = "",
            employmentStatus = " ",
        ).emissions()

        coVerify {
            api.getTeachers(
                page = 1,
                limit = 25,
                search = null,
                gender = null,
                employmentStatus = null,
                sortBy = null,
                sortOrder = null,
            )
        }
    }

    @Test
    fun `a refusal reaches the reader as Core's own copy, code attached`() = runTest {
        coEvery { api.getStudents(any(), any(), any(), any(), any(), any()) } returns errorResponse(
            code = 403,
            body = envelope(code = "E-100005", field = "_root", message = "Anda tidak memiliki akses"),
        )

        val error = repository.getPeople(DirectoryKind.STUDENT, 1, 25).error()

        assertEquals(ApiError.withCode("Anda tidak memiliki akses", "E-100005"), error.message)
    }

    /**
     * The same refusal on the other side of Core's `CR-` → `E-` rename. Nothing about it is special
     * to the client, and that is the point: the code travels verbatim and still names one error.
     */
    @Test
    fun `a legacy prefixed code survives to the reader and still matches its new spelling`() = runTest {
        coEvery { api.getStudents(any(), any(), any(), any(), any(), any()) } returns errorResponse(
            code = 403,
            body = envelope(code = "CR-100005", field = "_root", message = "Anda tidak memiliki akses"),
        )

        val error = repository.getPeople(DirectoryKind.STUDENT, 1, 25).error()

        assertEquals(ApiError.withCode("Anda tidak memiliki akses", "CR-100005"), error.message)
        assertTrue(
            "both prefixes name the same registry entry",
            ApiErrorCode.matches("CR-100005", "E-100005"),
        )
    }

    @Test
    fun `a refusal the server did not explain falls back to the status`() = runTest {
        coEvery { api.getStudents(any(), any(), any(), any(), any(), any()) } returns
            errorResponse(code = 500, body = "<html>bad gateway</html>")

        val error = repository.getPeople(DirectoryKind.STUDENT, 1, 25).error()

        assertEquals("Terjadi kesalahan server", error.message)
    }

    @Test
    fun `a dropped connection is reported as one`() = runTest {
        coEvery { api.getStudents(any(), any(), any(), any(), any(), any()) } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.getPeople(DirectoryKind.STUDENT, 1, 25).error().message)
    }

    @Test
    fun `a 200 with no body is not an empty list`() = runTest {
        coEvery { api.getStudents(any(), any(), any(), any(), any(), any()) } returns
            Response.success<DirectoryListResponse<DirectoryStudentDto>>(null)

        assertEquals("Data tidak ditemukan", repository.getPeople(DirectoryKind.STUDENT, 1, 25).error().message)
    }

    // ---- getPersonDetail ----

    @Test
    fun `the role-scoped detail alone is enough to render the screen`() = runTest {
        coEvery { api.getStudentDetail("stu-1") } returns Response.success(
            DirectoryObjectResponse(result = studentJson()),
        )

        val detail = repository.getPersonDetail(
            kind = DirectoryKind.STUDENT,
            profileId = "stu-1",
            userId = "user-1",
            withAccount = false,
        ).success()

        assertEquals("stu-1", detail.profileId)
        assertEquals("Budi", detail.account.name)
        assertEquals("X IPA 1", detail.schoolClass?.name)
        assertTrue(detail.profile is UserProfile.Student)
        assertFalse("the account read was never made", detail.rolesAvailable)
        assertEquals(emptyList<Any>(), detail.roles)
    }

    @Test
    fun `a forbidden account read leaves the rest of the record intact`() = runTest {
        coEvery { api.getStudentDetail("stu-1") } returns Response.success(
            DirectoryObjectResponse(result = studentJson()),
        )
        coEvery { api.getUserDetail("user-1") } returns errorResponse(
            code = 403,
            body = envelope(code = "E-100005", field = "_root", message = "Anda tidak memiliki akses"),
        )

        val detail = repository.getPersonDetail(DirectoryKind.STUDENT, "stu-1", "user-1", withAccount = true).success()

        assertEquals("Budi", detail.account.name)
        assertFalse(detail.rolesAvailable)
        assertEquals(DirectoryKind.STUDENT, detail.type)
    }

    @Test
    fun `an account read that throws is swallowed the same way`() = runTest {
        coEvery { api.getStudentDetail("stu-1") } returns Response.success(
            DirectoryObjectResponse(result = studentJson()),
        )
        coEvery { api.getUserDetail("user-1") } throws IOException("unreachable")

        val detail = repository.getPersonDetail(DirectoryKind.STUDENT, "stu-1", "user-1", withAccount = true).success()

        assertEquals("stu-1", detail.profileId)
        assertFalse(detail.rolesAvailable)
    }

    @Test
    fun `a permitted account read adds the roles and the derived type`() = runTest {
        coEvery { api.getStudentDetail("stu-1") } returns Response.success(
            DirectoryObjectResponse(result = studentJson()),
        )
        coEvery { api.getUserDetail("user-1") } returns Response.success(
            DirectoryObjectResponse(
                result = DirectoryUserDetailDto(
                    user = DirectoryAccountDto(id = "user-1", name = "Budi Santoso", email = "budi@sekolah.id"),
                    type = "STUDENT",
                    profile = JsonParser.parseString("""{ "id": "stu-1", "userId": "user-1", "hobby": "Memancing" }""").asJsonObject,
                    roles = listOf(DirectoryRoleDto(id = "role-1", name = "Siswa"), DirectoryRoleDto(id = null)),
                ),
            ),
        )

        val detail = repository.getPersonDetail(DirectoryKind.STUDENT, "stu-1", "user-1", withAccount = true).success()

        assertEquals("the account record wins over the thin nested one", "Budi Santoso", detail.account.name)
        assertTrue(detail.rolesAvailable)
        assertEquals(listOf("Siswa"), detail.roles.map { it.name })
        assertEquals(DirectoryKind.STUDENT, detail.type)
        assertEquals(
            "the normalized profile from the account endpoint is preferred",
            "Memancing",
            (detail.profile as UserProfile.Student).hobby,
        )
    }

    @Test
    fun `a failed role-scoped read is the end of it`() = runTest {
        coEvery { api.getTeacherDetail("tea-1") } returns errorResponse(
            code = 404,
            body = envelope(code = "E-140001", field = "_root", message = "Guru tidak ditemukan"),
        )

        val error = repository.getPersonDetail(DirectoryKind.TEACHER, "tea-1", "user-2", withAccount = true).error()

        assertEquals(ApiError.withCode("Guru tidak ditemukan", "E-140001"), error.message)
        coVerify(exactly = 0) { api.getUserDetail(any()) }
    }

    @Test
    fun `a detail response with no result is reported as not found`() = runTest {
        coEvery { api.getStaffDetail("sta-1") } returns Response.success(
            DirectoryObjectResponse<JsonObject>(result = null),
        )

        assertEquals(
            "Data tidak ditemukan",
            repository.getPersonDetail(DirectoryKind.STAFF, "sta-1", "user-3", withAccount = false).error().message,
        )
    }

    @Test
    fun `a thrown role-scoped read reports the connection, not a parse failure`() = runTest {
        coEvery { api.getStudentDetail("stu-1") } throws IOException("unreachable")

        assertEquals(
            "Masalah koneksi internet",
            repository.getPersonDetail(DirectoryKind.STUDENT, "stu-1", "user-1", withAccount = false).error().message,
        )
    }

    // ---- updatePerson ----

    @Test
    fun `an accepted save emits success`() = runTest {
        coEvery { api.updateUser("user-1", any()) } returns Response.success(
            DirectoryObjectResponse(result = JsonObject()),
        )

        val emissions = repository.updatePerson("user-1", CurrentUserRequest()).emissions()

        assertTrue(emissions.first() is Resource.Loading)
        assertTrue(emissions.last() is Resource.Success)
    }

    @Test
    fun `a rejected save carries both the banner copy and the field it belongs to`() = runTest {
        coEvery { api.updateUser("user-1", any()) } returns errorResponse(
            code = 409,
            body = envelope(code = "E-140002", field = "profile.nisn", message = "NISN sudah digunakan"),
        )

        val error = repository.updatePerson("user-1", CurrentUserRequest()).error()

        assertEquals(ApiError.withCode("NISN sudah digunakan", "E-140002"), error.message)
        val fieldError = error.fieldErrors.single()
        assertEquals("profile.nisn", fieldError.field)
        assertEquals(ApiError.withCode("NISN sudah digunakan", "E-140002"), fieldError.message)
        assertFalse(error.isUnauthorized)
    }

    @Test
    fun `an expired session is flagged so the screen can stay quiet about it`() = runTest {
        coEvery { api.updateUser("user-1", any()) } returns errorResponse(
            code = 401,
            body = envelope(code = "E-100003", field = "_root", message = "Sesi telah berakhir"),
        )

        val error = repository.updatePerson("user-1", CurrentUserRequest()).error()

        assertTrue(error.isUnauthorized)
    }

    @Test
    fun `a root-only refusal raises the banner and pins nothing to an input`() = runTest {
        coEvery { api.updateUser("user-1", any()) } returns errorResponse(
            code = 400,
            body = envelope(code = "E-140003", field = "_root", message = "Data yang dikirim tidak valid"),
        )

        val error = repository.updatePerson("user-1", CurrentUserRequest()).error()

        assertEquals(ApiError.withCode("Data yang dikirim tidak valid", "E-140003"), error.message)
        assertEquals(emptyList<Any>(), error.fieldErrors)
    }

    @Test
    fun `a save that never left the device reports the connection`() = runTest {
        coEvery { api.updateUser("user-1", any()) } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.updatePerson("user-1", CurrentUserRequest()).error().message)
    }

    @Test
    fun `a rejection with an unreadable body still says something`() = runTest {
        coEvery { api.updateUser("user-1", any()) } returns errorResponse(code = 400, body = "not json at all")

        assertEquals("Data yang dikirim tidak valid", repository.updatePerson("user-1", CurrentUserRequest()).error().message)
    }

    // ---- helpers ----

    private suspend fun <T> Flow<Resource<T>>.emissions(): List<Resource<T>> = toList()

    private suspend fun <T> Flow<Resource<T>>.success(): T =
        (emissions().last() as Resource.Success).data!!

    private suspend fun <T> Flow<Resource<T>>.error(): Resource.Error<T> =
        emissions().last() as Resource.Error<T>

    private fun <T> errorResponse(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun envelope(code: String, field: String, message: String) = """
        { "success": false, "message": "Request failed",
          "errors": [ { "code": "$code", "field": "$field", "message": "$message" } ] }
    """.trimIndent()

    private fun studentJson(): JsonObject = JsonParser.parseString(
        """
        {
          "id": "stu-1",
          "userId": "user-1",
          "nisn": "0051234567",
          "hobby": "Membaca",
          "user": { "id": "user-1", "name": "Budi" },
          "class": { "id": "class-1", "name": "X IPA 1", "grade": 10, "academicYear": "2026/2027" }
        }
        """.trimIndent(),
    ).asJsonObject
}
