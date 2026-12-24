package com.android.feature.classroster.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.feature.classroster.data.remote.ClassRosterApiService
import com.android.feature.classroster.data.remote.dto.AssignStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.AssignStudentsResultDto
import com.android.feature.classroster.data.remote.dto.AvailableStudentDto
import com.android.feature.classroster.data.remote.dto.ClassDetailDto
import com.android.feature.classroster.data.remote.dto.ClassDto
import com.android.feature.classroster.data.remote.dto.ClassRosterListResponse
import com.android.feature.classroster.data.remote.dto.ClassRosterObjectResponse
import com.android.feature.classroster.data.remote.dto.MoveStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.MoveStudentsResultDto
import com.android.feature.classroster.data.remote.dto.RosterStudentDto
import com.android.feature.classroster.data.remote.dto.UnassignStudentsRequestDto
import com.android.feature.classroster.data.remote.dto.UnassignStudentsResultDto
import com.google.gson.GsonBuilder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ClassRosterRepositoryImplTest {

    private val api = mockk<ClassRosterApiService>()
    private val repository = ClassRosterRepositoryImpl(api)

    // ---- getClasses ----

    @Test
    fun `the class list is loaded then delivered`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns Response.success(
            ClassRosterListResponse(
                result = listOf(
                    ClassDto(id = "class-1", name = "X IPA 1", grade = 10, studentsCount = 36),
                ),
            ),
        )

        val emissions = repository.getClasses().emissions()

        assertTrue("a reader must see the spinner before the rows", emissions.first() is Resource.Loading)
        val classes = (emissions.last() as Resource.Success).data!!
        assertEquals(listOf("class-1"), classes.map { it.id })
        assertEquals(36, classes.single().studentsCount)
    }

    /**
     * `GET api/classes` takes Core's shared pagination schema, which defaults `limit` to 10 and caps
     * it at 1000. A page size that is not sent is therefore a page size of ten — the eleventh rombel
     * onward simply is not there, with nothing in the response to say so. The filters travel in the
     * same call and are asserted alongside it.
     */
    @Test
    fun `an explicit page size travels with every class read, together with the filters`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns
            Response.success(ClassRosterListResponse(result = emptyList<ClassDto>()))

        repository.getClasses(search = "X IPA", academicYear = "2026/2027", grade = 10).emissions()

        coVerify {
            api.getClasses(
                limit = 100,
                page = 1,
                search = "X IPA",
                academicYear = "2026/2027",
                grade = 10,
            )
        }
    }

    @Test
    fun `a blank search is dropped rather than sent as an empty string`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns
            Response.success(ClassRosterListResponse(result = emptyList<ClassDto>()))

        repository.getClasses(search = "   ").emissions()

        coVerify { api.getClasses(limit = 100, page = 1, search = null, academicYear = null, grade = null) }
    }

    @Test
    fun `a class list with no result is an empty list, not a failure`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns
            Response.success(ClassRosterListResponse<ClassDto>(result = null))

        assertEquals(emptyList<Any>(), repository.getClasses().success())
    }

    // ---- getAcademicYears ----

    @Test
    fun `the academic years come back in the order Core sent them`() = runTest {
        coEvery { api.getAcademicYears() } returns
            Response.success(ClassRosterListResponse(result = listOf("2026/2027", "2025/2026")))

        assertEquals(listOf("2026/2027", "2025/2026"), repository.getAcademicYears().success())
    }

    // ---- getClassDetail ----

    @Test
    fun `a class detail carries its roster`() = runTest {
        coEvery { api.getClassDetail("class-1") } returns Response.success(
            ClassRosterObjectResponse(
                result = ClassDetailDto(
                    id = "class-1",
                    name = "X IPA 1",
                    students = listOf(RosterStudentDto(id = "s1", name = "Budi", enrollmentStatus = "ACTIVE")),
                ),
            ),
        )

        val detail = repository.getClassDetail("class-1").success()

        assertEquals("X IPA 1", detail.name)
        assertEquals(listOf("s1"), detail.students.map { it.id })
    }

    @Test
    fun `a detail response with no result is reported rather than mapped to an empty class`() = runTest {
        coEvery { api.getClassDetail("class-1") } returns
            Response.success(ClassRosterObjectResponse<ClassDetailDto>(result = null))

        assertEquals("Gagal memproses data", repository.getClassDetail("class-1").error().message)
    }

    // ---- getAvailableStudents ----

    /**
     * No page size is asserted here because the route takes none: unlike `api/classes` it does not
     * use Core's pagination schema at all, and caps the result server-side instead. That cap is a
     * real limitation of this screen, tracked separately — it is not something the client can send
     * its way out of, so there is nothing here to pin.
     */
    @Test
    fun `the search reaches the available-students route`() = runTest {
        coEvery { api.getAvailableStudents(any(), any()) } returns Response.success(
            ClassRosterListResponse(result = listOf(AvailableStudentDto(id = "a1", name = "Budi"))),
        )

        val students = repository.getAvailableStudents("class-1", search = "budi").success()

        assertEquals(listOf("a1"), students.map { it.id })
        coVerify { api.getAvailableStudents("class-1", "budi") }
    }

    @Test
    fun `a blank available-students search is dropped too`() = runTest {
        coEvery { api.getAvailableStudents(any(), any()) } returns
            Response.success(ClassRosterListResponse(result = emptyList<AvailableStudentDto>()))

        repository.getAvailableStudents("class-1", search = " ").emissions()

        coVerify { api.getAvailableStudents("class-1", null) }
    }

    // ---- assignStudents ----

    @Test
    fun `an assign posts exactly the ids it was given`() = runTest {
        coEvery { api.assignStudents(any(), any()) } returns
            Response.success(ClassRosterObjectResponse(result = AssignStudentsResultDto()))

        val emissions = repository.assignStudents("class-1", listOf("s1", "s2")).emissions()

        assertTrue(emissions.first() is Resource.Loading)
        assertTrue(emissions.last() is Resource.Success)
        coVerify { api.assignStudents("class-1", AssignStudentsRequestDto(listOf("s1", "s2"))) }
    }

    // ---- moveStudents ----

    @Test
    fun `a move reports the count Core actually moved`() = runTest {
        coEvery { api.moveStudents(any(), any()) } returns
            Response.success(ClassRosterObjectResponse(result = MoveStudentsResultDto(moved = 2)))

        assertEquals(2, repository.moveStudents("class-1", "class-2", listOf("s1", "s2", "s3")).success())
        coVerify { api.moveStudents("class-1", MoveStudentsRequestDto("class-2", listOf("s1", "s2", "s3"))) }
    }

    /** No count is not a count of zero — the screen would otherwise announce "0 siswa dipindahkan". */
    @Test
    fun `a move that came back without a count is a failure`() = runTest {
        coEvery { api.moveStudents(any(), any()) } returns
            Response.success(ClassRosterObjectResponse(result = MoveStudentsResultDto(moved = null)))

        assertEquals("Gagal memproses data", repository.moveStudents("class-1", "class-2", listOf("s1")).error().message)
    }

    // ---- unassignStudents ----

    @Test
    fun `a removal posts exactly the ids it was given`() = runTest {
        coEvery { api.unassignStudents(any(), any()) } returns
            Response.success(ClassRosterObjectResponse(result = UnassignStudentsResultDto()))

        repository.unassignStudents("class-1", listOf("s1")).emissions()

        coVerify { api.unassignStudents("class-1", UnassignStudentsRequestDto(listOf("s1"))) }
    }

    /** Core reads `studentIds` alone here and drops anything else without an error, which hid SG-761. */
    @Test
    fun `the body of a removal holds the students and nothing else, not even an empty field`() = runTest {
        val body = slot<UnassignStudentsRequestDto>()
        coEvery { api.unassignStudents(any(), capture(body)) } returns
            Response.success(ClassRosterObjectResponse(result = UnassignStudentsResultDto()))

        repository.unassignStudents("class-1", listOf("s1", "s2")).emissions()

        assertEquals(
            """{"studentIds":["s1","s2"]}""",
            GsonBuilder().serializeNulls().create().toJson(body.captured),
        )
    }

    // ---- failures ----

    @Test
    fun `a refusal reaches the reader as Core's own copy, code attached`() = runTest {
        coEvery { api.moveStudents(any(), any()) } returns errorResponse(
            code = 400,
            body = envelope(code = "E-150006", field = "targetClassId", message = "Kelas tujuan sama dengan kelas asal"),
        )

        val error = repository.moveStudents("class-1", "class-1", listOf("s1")).error()

        assertEquals(ApiError.withCode("Kelas tujuan sama dengan kelas asal", "E-150006"), error.message)
    }

    /**
     * The same refusal on the other side of Core's `CR-` → `E-` rename. Nothing about it is special
     * to the client, and that is the point: the code travels verbatim and still names one error.
     */
    @Test
    fun `a legacy prefixed code survives to the reader and still matches its new spelling`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns errorResponse(
            code = 403,
            body = envelope(code = "CR-100005", field = "_root", message = "Anda tidak memiliki akses"),
        )

        val error = repository.getClasses().error()

        assertEquals(ApiError.withCode("Anda tidak memiliki akses", "CR-100005"), error.message)
        assertTrue(
            "both prefixes name the same registry entry",
            ApiErrorCode.matches("CR-100005", "E-100005"),
        )
    }

    @Test
    fun `several validation messages are all shown, not just the first`() = runTest {
        coEvery { api.assignStudents(any(), any()) } returns errorResponse(
            code = 400,
            body = """
                { "success": false, "message": "Request failed",
                  "errors": [
                    { "code": "E-150004", "field": "studentIds", "message": "Siswa sudah terdaftar" },
                    { "code": "E-150005", "field": "studentIds", "message": "Siswa tidak ditemukan" }
                  ] }
            """.trimIndent(),
        )

        val error = repository.assignStudents("class-1", listOf("s1", "s2")).error()

        assertEquals(
            "Siswa sudah terdaftar (E-150004)\nSiswa tidak ditemukan (E-150005)",
            error.message,
        )
    }

    @Test
    fun `an envelope with no errors array still yields its top-level message`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns errorResponse(
            code = 422,
            body = """{ "success": false, "message": "Unprocessable Entity" }""",
        )

        assertEquals("Unprocessable Entity", repository.getClasses().error().message)
    }

    @Test
    fun `a refusal the server did not explain falls back to the status`() = runTest {
        val expected = mapOf(
            400 to "Data yang dikirim tidak valid",
            401 to "Sesi telah berakhir, silakan login kembali",
            403 to "Anda tidak memiliki akses",
            404 to "Data tidak ditemukan",
            500 to "Terjadi kesalahan server",
            418 to "Terjadi kesalahan tidak terduga",
        )

        expected.forEach { (status, message) ->
            coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns
                errorResponse(code = status, body = "<html>gateway</html>")

            assertEquals("HTTP $status", message, repository.getClasses().error().message)
        }
    }

    @Test
    fun `a dropped connection is reported as one`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.getClasses().error().message)
    }

    @Test
    fun `a thrown HTTP failure is reported as a server error`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } throws
            HttpException(errorResponse<Unit>(code = 502, body = "bad gateway"))

        assertEquals("Terjadi kesalahan server", repository.getClasses().error().message)
    }

    @Test
    fun `anything else thrown still says something`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } throws IllegalStateException("gson blew up")

        assertEquals("gson blew up", repository.getClasses().error().message)
    }

    /**
     * The mutations run through a second flow helper of their own, so its failure paths have to be
     * proven separately: a move that never left the device must say so, not report success and let
     * the roster re-read paper over students that were never moved.
     */
    @Test
    fun `a mutation that never left the device reports the connection`() = runTest {
        coEvery { api.moveStudents(any(), any()) } throws IOException("unreachable")

        assertEquals(
            "Masalah koneksi internet",
            repository.moveStudents("class-1", "class-2", listOf("s1")).error().message,
        )
    }

    @Test
    fun `a mutation refused at the HTTP layer is reported as a server error`() = runTest {
        coEvery { api.unassignStudents(any(), any()) } throws
            HttpException(errorResponse<Unit>(code = 503, body = "unavailable"))

        assertEquals(
            "Terjadi kesalahan server",
            repository.unassignStudents("class-1", listOf("s1")).error().message,
        )
    }

    @Test
    fun `anything else thrown by a mutation still says something`() = runTest {
        coEvery { api.assignStudents(any(), any()) } throws IllegalStateException("gson blew up")

        assertEquals("gson blew up", repository.assignStudents("class-1", listOf("s1")).error().message)
    }

    @Test
    fun `a 200 with no body is not an empty list`() = runTest {
        coEvery { api.getClasses(any(), any(), any(), any(), any()) } returns
            Response.success<ClassRosterListResponse<ClassDto>>(null)

        assertEquals("Data tidak ditemukan", repository.getClasses().error().message)
    }

    @Test
    fun `a 200 with no body on a mutation is not a silent success`() = runTest {
        coEvery { api.assignStudents(any(), any()) } returns
            Response.success<ClassRosterObjectResponse<AssignStudentsResultDto>>(null)

        assertEquals("Data tidak ditemukan", repository.assignStudents("class-1", listOf("s1")).error().message)
    }

    // ---- helpers ----

    private suspend fun <T> Flow<Resource<T>>.emissions(): List<Resource<T>> = toList()

    private suspend fun <T> Flow<Resource<T>>.success(): T = (emissions().last() as Resource.Success).data!!

    private suspend fun <T> Flow<Resource<T>>.error(): Resource.Error<T> = emissions().last() as Resource.Error<T>

    private fun <T> errorResponse(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun envelope(code: String, field: String, message: String) = """
        { "success": false, "message": "Request failed",
          "errors": [ { "code": "$code", "field": "$field", "message": "$message" } ] }
    """.trimIndent()
}
