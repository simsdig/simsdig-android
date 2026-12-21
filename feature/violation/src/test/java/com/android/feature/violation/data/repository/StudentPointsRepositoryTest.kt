package com.android.feature.violation.data.repository

import com.android.core.common.Resource
import com.android.feature.violation.achievementOptionsResponse
import com.android.feature.violation.classesResponse
import com.android.feature.violation.data.remote.ViolationApiService
import com.android.feature.violation.data.remote.dto.ClassOptionDto
import com.android.feature.violation.data.remote.dto.ClassOptionsResponse
import com.android.feature.violation.data.remote.dto.CreatePointReductionRequest
import com.android.feature.violation.data.remote.dto.ViolationMetaDto
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.StudentPointsFilter
import com.android.feature.violation.errorBody
import com.android.feature.violation.reductionResponse
import com.android.feature.violation.studentDetailResponse
import com.android.feature.violation.studentPointsResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class StudentPointsRepositoryTest {

    private val api = mockk<ViolationApiService>()
    private val repository = ViolationRepositoryImpl(api)

    private val reduction = NewPointReduction(points = 5, reason = "Juara", achievementId = "ach_1", idempotencyKey = "key-1")

    private fun <T> failed(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    @Test
    fun `the ranking sends the filter and only a real search`() = runTest {
        coEvery { api.getStudentPoints(any(), any(), any(), any(), any()) } returns Response.success(studentPointsResponse())

        repository.getStudentPoints(StudentPointsFilter(search = "an", classId = "cls_1", atLimitOnly = true), 2, 20)
        repository.getStudentPoints(StudentPointsFilter(search = " andi "), 1, 20)

        coVerify { api.getStudentPoints(2, 20, null, "cls_1", "true") }
        coVerify { api.getStudentPoints(1, 20, "andi", null, null) }
    }

    @Test
    fun `the detail, options and classes are mapped`() = runTest {
        coEvery { api.getStudentPointsDetail("stu_9") } returns Response.success(studentDetailResponse())
        coEvery { api.getAchievementOptions("stu_9") } returns Response.success(achievementOptionsResponse())
        coEvery { api.getClasses(1, any()) } returns Response.success(classesResponse())

        assertEquals(45, (repository.getStudentPointsDetail("stu_9") as Resource.Success).data!!.student.points)
        assertEquals(1, (repository.getAchievementOptions("stu_9") as Resource.Success).data!!.size)
        assertEquals(2, (repository.getClassOptions() as Resource.Success).data!!.size)
    }

    @Test
    fun `every page of rombels is read, so none is missing from the filter`() = runTest {
        fun page(vararg ids: String, total: Int) = Response.success(
            ClassOptionsResponse(
                success = true,
                result = ids.map { ClassOptionDto(id = it, name = it, academicStartYear = 2026) },
                meta = ViolationMetaDto(total = total, page = 1, limit = 1000)
            )
        )
        coEvery { api.getClasses(1, 1000) } returns page(*Array(1000) { "c$it" }, total = 1001)
        coEvery { api.getClasses(2, 1000) } returns page("c1000", total = 1001)

        val classes = (repository.getClassOptions() as Resource.Success).data!!

        assertEquals(1001, classes.size)
        coVerify(exactly = 1) { api.getClasses(2, 1000) }
    }

    @Test
    fun `a failed rombel page fails the whole list rather than offering a partial menu`() = runTest {
        coEvery { api.getClasses(1, any()) } throws IOException("offline")

        assertTrue(repository.getClassOptions() is Resource.Error)
    }

    @Test
    fun `an unknown student keeps Core's code so the screen can say it is gone`() = runTest {
        coEvery { api.getStudentPointsDetail("x") } returns
            failed(404, errorBody("E-540010", "studentId", "Siswa tidak ditemukan"))

        val error = repository.getStudentPointsDetail("x") as Resource.Error

        assertEquals(ViolationErrorKind.STUDENT_NOT_FOUND_SINGLE, ViolationErrorKind.of(error.code))
        assertTrue(error.message!!.startsWith("Siswa tidak ditemukan"))
    }

    @Test
    fun `a reduction is sent once with its key and answers success`() = runTest {
        val body = slot<CreatePointReductionRequest>()
        coEvery { api.recordReduction("stu_9", capture(body)) } returns Response.success(201, reductionResponse())

        val result = repository.recordReduction("stu_9", reduction)

        assertTrue(result is Resource.Success)
        assertEquals("key-1", body.captured.idempotencyKey)
        assertEquals("ach_1", body.captured.achievementId)
    }

    @Test
    fun `a reduction over the total keeps the field error under points`() = runTest {
        coEvery { api.recordReduction(any(), any()) } returns failed(
            400,
            errorBody("E-540011", "points", "Pengurangan poin melebihi total poin siswa saat ini (3 poin)")
        )

        val error = repository.recordReduction("stu_9", reduction) as Resource.Error

        assertEquals(ViolationErrorKind.REDUCTION_EXCEEDS_TOTAL, ViolationErrorKind.of(error.code))
        assertEquals("points", error.fieldErrors.single().field)
    }

    @Test
    fun `an offline reduction is not retried behind the user's back`() = runTest {
        coEvery { api.recordReduction(any(), any()) } throws IOException("offline")

        val error = repository.recordReduction("stu_9", reduction) as Resource.Error

        assertTrue(error.isOffline)
        coVerify(exactly = 1) { api.recordReduction(any(), any()) }
    }

    @Test
    fun `a refused ranking is a refusal`() = runTest {
        coEvery { api.getStudentPoints(any(), any(), any(), any(), any()) } returns
            failed(403, """{"success":false,"message":"Akses ditolak","errors":[]}""")

        val error = repository.getStudentPoints(StudentPointsFilter(), 1, 20) as Resource.Error

        assertTrue(error.message!!.startsWith("Akses ditolak"))
    }
}
