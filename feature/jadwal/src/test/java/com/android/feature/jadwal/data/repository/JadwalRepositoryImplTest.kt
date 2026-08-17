package com.android.feature.jadwal.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiError
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.jadwal.FakeUserRepository
import com.android.feature.jadwal.currentUser
import com.android.feature.jadwal.data.remote.JadwalApiService
import com.android.feature.jadwal.data.remote.dto.AcademicPeriodItemDto
import com.android.feature.jadwal.data.remote.dto.AcademicPeriodListResponse
import com.android.feature.jadwal.data.remote.dto.ClassDto
import com.android.feature.jadwal.data.remote.dto.ClassSubjectDto
import com.android.feature.jadwal.data.remote.dto.ScheduleDto
import com.android.feature.jadwal.data.remote.dto.ScheduleListResponse
import com.android.feature.jadwal.data.remote.dto.SubjectDto
import com.android.feature.jadwal.data.remote.dto.TimeSlotDto
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.staffProfile
import com.android.feature.jadwal.studentProfile
import com.android.feature.jadwal.teacherProfile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The timetable has no "mine" endpoint: `GET api/schedules` answers with the whole school unless the
 * caller narrows it, so this repository resolves the scope itself from the signed-in profile —
 * exactly what Core does server-side for `GET api/calendar`. Which is why most of what is asserted
 * here is *what was asked for*, not what came back: a scope that stops travelling does not fail, it
 * quietly shows a reader somebody else's lessons (AND-87).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class JadwalRepositoryImplTest {

    private val api = mockk<JadwalApiService>()
    private val userRepository = FakeUserRepository()
    private val repository = JadwalRepositoryImpl(api, userRepository)

    @Before
    fun setUp() {
        coEvery { api.getAcademicPeriods() } returns Response.success(
            AcademicPeriodListResponse(
                success = true,
                result = listOf(
                    AcademicPeriodItemDto(id = "ap-old", name = "Genap 2025/2026", isActive = false),
                    AcademicPeriodItemDto(id = "ap-1", name = "Ganjil 2026/2027", isActive = true),
                ),
            ),
        )
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns scheduleResponse()
    }

    // ---- who the read is scoped to ----

    @Test
    fun `a student's read carries their rombel and nobody else's`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = studentProfile(classId = "class-1")))
        }

        repository.getSchedules().success()

        coVerify {
            api.getSchedules(
                academicPeriodId = "ap-1",
                classId = "class-1",
                teacherId = null,
                dayOfWeek = null,
            )
        }
    }

    @Test
    fun `a teacher's read carries their own teacher id instead`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = teacherProfile(id = "teacher-1"), type = UserType.TEACHER))
        }

        repository.getSchedules().success()

        coVerify {
            api.getSchedules(
                academicPeriodId = "ap-1",
                classId = null,
                teacherId = "teacher-1",
                dayOfWeek = null,
            )
        }
    }

    /** Staff and admin hold no rombel and teach nothing, so the whole school is the useful answer. */
    @Test
    fun `staff and accounts with no role profile read the school-wide timetable`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = staffProfile(), type = UserType.STAFF))
        }
        repository.getSchedules().success()

        val general = JadwalRepositoryImpl(api, userRepository)
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = UserProfile.General, type = UserType.GENERAL))
        }
        general.getSchedules().success()

        coVerify(exactly = 2) {
            api.getSchedules(academicPeriodId = "ap-1", classId = null, teacherId = null, dayOfWeek = null)
        }
    }

    /** A teacher record with no id of its own cannot be narrowed to; the read stays wide. */
    @Test
    fun `a teacher with a blank id falls back to the whole school`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = teacherProfile(id = "  "), type = UserType.TEACHER))
        }

        repository.getSchedules().success()

        coVerify { api.getSchedules(academicPeriodId = "ap-1", classId = null, teacherId = null, dayOfWeek = null) }
    }

    /**
     * A student with no rombel has no timetable at all. Falling back to an unfiltered read here
     * would hand them the entire school's — the very thing the scoping exists to prevent — so the
     * answer is an empty one, and the route is never called.
     */
    @Test
    fun `a student without a rombel gets an empty timetable and no request`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = studentProfile(classId = null)))
        }

        assertEquals(emptyList<ScheduleEntry>(), repository.getSchedules().success())

        coVerify(exactly = 0) { api.getSchedules(any(), any(), any(), any()) }
    }

    // ---- when the scope cannot be resolved ----

    @Test
    fun `a profile read that failed fails the timetable rather than widening it`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Error("Unable to authenticate you. (E-100003)", isUnauthorized = true)
        }

        val error = repository.getSchedules().error()

        assertEquals("Unable to authenticate you. (E-100003)", error.message)
        assertTrue("the session is gone; the screen has to know", error.isUnauthorized)
        coVerify(exactly = 0) { api.getSchedules(any(), any(), any(), any()) }
    }

    /** No user and no explanation still has to reach the screen as a sentence. */
    @Test
    fun `an unresolved scope with nothing to say says so anyway`() = runTest {
        userRepository.currentUserAnswer = { Resource.Idle() }

        assertEquals(JadwalErrors.SCOPE_UNRESOLVED, repository.getSchedules().error().message)
    }

    // ---- the session-scoped cache ----

    @Test
    fun `reopening the screen is served from memory instead of the network`() = runTest {
        repository.getSchedules().success()
        val second = repository.getSchedules().success()

        coVerify(exactly = 1) { api.getSchedules(any(), any(), any(), any()) }
        assertEquals(listOf("schedule-1"), second.map { it.id })
    }

    /**
     * Pull-to-refresh has to reach past both caches: the timetable's own and the profile's. Re-reading
     * the profile is what lets a student who was just placed in a rombel see a timetable at all.
     */
    @Test
    fun `a forced refresh re-reads the profile as well as the timetable`() = runTest {
        repository.getSchedules().success()
        repository.getSchedules(forceRefresh = true).success()

        assertEquals(listOf(false, true), userRepository.currentUserCalls)
        coVerify(exactly = 2) { api.getSchedules(any(), any(), any(), any()) }
    }

    /** The scope is the cache key: one rombel's timetable must never be served to another. */
    @Test
    fun `a different rombel is a different entry`() = runTest {
        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = studentProfile(classId = "class-1")))
        }
        coEvery { api.getSchedules(any(), "class-1", any(), any()) } returns scheduleResponse(id = "class-1-senin")
        coEvery { api.getSchedules(any(), "class-2", any(), any()) } returns scheduleResponse(id = "class-2-senin")

        assertEquals(listOf("class-1-senin"), repository.getSchedules().success().map { it.id })

        userRepository.currentUserAnswer = {
            Resource.Success(currentUser(profile = studentProfile(classId = "class-2")))
        }
        assertEquals(listOf("class-2-senin"), repository.getSchedules().success().map { it.id })

        coVerify(exactly = 2) { api.getSchedules(any(), any(), any(), any()) }
    }

    @Test
    fun `a failed read is not cached, so a retry actually retries`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns errorResponse(500, "<html>gateway</html>")
        repository.getSchedules().error()

        coEvery { api.getSchedules(any(), any(), any(), any()) } returns scheduleResponse()

        assertEquals(listOf("schedule-1"), repository.getSchedules().success().map { it.id })
    }

    // ---- the active academic period ----

    /**
     * Without it the timetable stacks last semester's periods on top of this one's. It flips twice a
     * year, so it is resolved once and kept for the session — a forced refresh re-reads the lessons,
     * not the calendar of periods.
     */
    @Test
    fun `the active period is looked up once and reused`() = runTest {
        repository.getSchedules().success()
        repository.getSchedules(forceRefresh = true).success()

        coVerify(exactly = 1) { api.getAcademicPeriods() }
        coVerify(exactly = 2) { api.getSchedules("ap-1", any(), any(), any()) }
    }

    /**
     * A period lookup that fails degrades to an unfiltered read rather than failing the screen: a
     * timetable carrying two semesters is worse than one, but it still beats no timetable over a
     * secondary filter.
     */
    @Test
    fun `a period lookup that fails still leaves a timetable on screen`() = runTest {
        val cases = listOf<() -> Unit>(
            { coEvery { api.getAcademicPeriods() } throws IOException("unreachable") },
            { coEvery { api.getAcademicPeriods() } returns errorResponse(500, "boom") },
            {
                coEvery { api.getAcademicPeriods() } returns
                    Response.success(AcademicPeriodListResponse(success = false, result = emptyList()))
            },
            {
                coEvery { api.getAcademicPeriods() } returns Response.success(
                    AcademicPeriodListResponse(
                        success = true,
                        result = listOf(AcademicPeriodItemDto(id = "ap-old", isActive = false)),
                    ),
                )
            },
            {
                coEvery { api.getAcademicPeriods() } returns Response.success(
                    AcademicPeriodListResponse(
                        success = true,
                        result = listOf(AcademicPeriodItemDto(id = "   ", isActive = true)),
                    ),
                )
            },
        )

        cases.forEach { arrange ->
            arrange()
            val isolated = JadwalRepositoryImpl(api, userRepository)

            assertEquals(listOf("schedule-1"), isolated.getSchedules().success().map { it.id })
        }

        coVerify(exactly = cases.size) {
            api.getSchedules(academicPeriodId = null, classId = "class-1", teacherId = null, dayOfWeek = null)
        }
    }

    // ---- what came back ----

    @Test
    fun `the rows are mapped and ordered by day then slot`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns Response.success(
            ScheduleListResponse(
                success = true,
                result = listOf(scheduleDto("selasa-1", day = 2, order = 1), scheduleDto("senin-2", day = 1, order = 2)),
            ),
        )

        val entries = repository.getSchedules().success()

        assertEquals(listOf("senin-2", "selasa-1"), entries.map { it.id })
        assertEquals(listOf(1, 2), entries.map { it.dayOfWeek })
    }

    // ---- failures ----

    /**
     * The server's own copy with its registry code appended (AND-95), so a screenshot names one
     * specific refusal. The code is never compared as a raw string: Core renamed the `CR-` prefix to
     * `E-` and both spellings still name the same registry entry (AND-94).
     */
    @Test
    fun `a refusal reaches the reader as Core's own copy, code attached`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns errorResponse(
            code = 401,
            body = """
                { "success": false, "message": "Request failed",
                  "errors": [ { "code": "CR-100003", "field": "_root", "message": "Unable to authenticate you." } ] }
            """.trimIndent(),
        )

        val error = repository.getSchedules().error()

        assertEquals(ApiError.withCode("Unable to authenticate you.", "CR-100003"), error.message)
        assertTrue(
            "both prefixes name the same registry entry",
            ApiErrorCode.matches("CR-100003", "E-100003"),
        )
    }

    @Test
    fun `a refusal the server did not explain falls back to the status`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns errorResponse(502, "<html>gateway</html>")

        assertEquals("Terjadi kesalahan: 502", repository.getSchedules().error().message)
    }

    @Test
    fun `a 200 with no body at all is not an empty timetable`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns Response.success<ScheduleListResponse>(null)

        assertEquals(JadwalErrors.EMPTY_RESPONSE, repository.getSchedules().error().message)
    }

    /** A 200 that says `success: false` is Core disagreeing with its own status line. */
    @Test
    fun `a 200 the server itself calls a failure is one`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns
            Response.success(ScheduleListResponse(success = false, message = "Gagal memuat jadwal"))
        assertEquals("Gagal memuat jadwal", repository.getSchedules().error().message)

        val silent = JadwalRepositoryImpl(api, userRepository)
        coEvery { api.getSchedules(any(), any(), any(), any()) } returns
            Response.success(ScheduleListResponse(success = false, message = null))
        assertEquals(JadwalErrors.UNEXPECTED_ERROR, silent.getSchedules().error().message)
    }

    @Test
    fun `a dropped connection is reported as one, after the retries are spent`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } throws IOException("unreachable")

        assertEquals(JadwalErrors.CONNECTION_ERROR, repository.getSchedules().error().message)
        coVerify(exactly = 3) { api.getSchedules(any(), any(), any(), any()) }
    }

    /** The retry is the point: a timetable read that trips over one dropped packet still lands. */
    @Test
    fun `a read that fails twice still succeeds on the third attempt`() = runTest {
        var attempts = 0
        coEvery { api.getSchedules(any(), any(), any(), any()) } coAnswers {
            attempts++
            if (attempts < 3) throw IOException("unreachable") else scheduleResponse()
        }

        assertEquals(listOf("schedule-1"), repository.getSchedules().success().map { it.id })
        assertEquals(3, attempts)
    }

    @Test
    fun `a thrown HTTP failure is reported as a server error`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))

        assertEquals(JadwalErrors.SERVER_ERROR, repository.getSchedules().error().message)
    }

    @Test
    fun `anything else thrown still says something`() = runTest {
        coEvery { api.getSchedules(any(), any(), any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.getSchedules().error().message)

        val silent = JadwalRepositoryImpl(api, userRepository)
        coEvery { api.getSchedules(any(), any(), any(), any()) } throws NullPointerException()
        assertEquals(JadwalErrors.UNEXPECTED_ERROR, silent.getSchedules().error().message)
    }

    // ---- helpers ----

    private fun Resource<List<ScheduleEntry>>.success(): List<ScheduleEntry> =
        (this as Resource.Success).data!!

    private fun Resource<List<ScheduleEntry>>.error(): Resource.Error<List<ScheduleEntry>> =
        this as Resource.Error<List<ScheduleEntry>>

    private fun scheduleResponse(id: String = "schedule-1") =
        Response.success(ScheduleListResponse(success = true, result = listOf(scheduleDto(id))))

    private fun scheduleDto(id: String, day: Int = 1, order: Int = 1) = ScheduleDto(
        id = id,
        dayOfWeek = day,
        classSubject = ClassSubjectDto(
            clazz = ClassDto(id = "class-1", name = "XII IPA 1", grade = 12),
            subject = SubjectDto(name = "Matematika", code = "MTK"),
        ),
        timeSlot = TimeSlotDto(name = "Jam ke-$order", startTime = "07:00", endTime = "07:45", order = order),
    )

    private fun <T> errorResponse(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))
}
