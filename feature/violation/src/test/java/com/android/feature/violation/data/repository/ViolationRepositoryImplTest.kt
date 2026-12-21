package com.android.feature.violation.data.repository

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.feature.violation.USER_ID
import com.android.feature.violation.data.remote.ViolationApiService
import com.android.feature.violation.data.remote.dto.ReviewViolationRequest
import com.android.feature.violation.data.remote.dto.ViolationResponse
import com.android.feature.violation.detailResponse
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.errorBody
import com.android.feature.violation.listResponse
import com.android.feature.violation.studentOptionsResponse
import com.android.feature.violation.typesResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

class ViolationRepositoryImplTest {

    private val api = mockk<ViolationApiService>()
    private val repository = ViolationRepositoryImpl(api)

    private val create = CreateViolationReport(
        violationTypeId = "vt_1",
        studentIds = listOf("stu_1"),
        date = LocalDate.of(2026, 11, 3),
        description = null,
        photoKeys = emptyList()
    )

    private fun <T> failed(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun <T> Resource<T>.error(): Resource.Error<T> = this as Resource.Error<T>

    @Test
    fun `the list sends the filter as query parameters and maps the page`() = runTest {
        coEvery { api.getViolations(any(), any(), any(), any(), any(), any()) } returns Response.success(listResponse())

        val filter = ViolationReportFilter(
            search = " Terlambat ",
            status = ViolationStatus.PENDING,
            from = LocalDate.of(2026, 11, 1),
            to = LocalDate.of(2026, 11, 30)
        )
        val page = (repository.getReports(filter, page = 1, limit = 2) as Resource.Success).data!!

        assertEquals(listOf("vr_1", "vr_2"), page.items.map { it.id })
        assertTrue(page.hasMore)
        coVerify(exactly = 1) {
            api.getViolations(1, 2, "Terlambat", "PENDING", "2026-11-01", "2026-11-30")
        }
    }

    @Test
    fun `a search shorter than three characters is not sent, because Core would refuse it`() = runTest {
        coEvery { api.getViolations(any(), any(), any(), any(), any(), any()) } returns Response.success(listResponse())

        repository.getReports(ViolationReportFilter(search = "ab"), 1, 20)

        coVerify { api.getViolations(1, 20, null, null, null, null) }
    }

    @Test
    fun `the detail is mapped`() = runTest {
        coEvery { api.getViolation("vr_3") } returns Response.success(detailResponse())

        val report = (repository.getReport("vr_3") as Resource.Success).data!!

        assertEquals("vr_3", report.id)
        assertTrue(report.isOwnedBy(USER_ID))
    }

    @Test
    fun `reading someone else's report says it is only for the reporter, keeping the code`() = runTest {
        coEvery { api.getViolation("vr_x") } returns failed(
            403,
            errorBody("E-540008", "_root", "Hanya pelapor yang dapat menghapus laporan pelanggaran ini")
        )

        val error = repository.getReport("vr_x").error()

        assertEquals(ViolationErrors.DETAIL_NOT_REPORTER, error.message)
        assertEquals(ViolationErrorKind.NOT_REPORTER, ViolationErrorKind.of(error.code))
    }

    @Test
    fun `a missing report surfaces the server message and its code`() = runTest {
        coEvery { api.getViolation("gone") } returns failed(
            404,
            errorBody("E-540005", "_root", "Laporan pelanggaran tidak ditemukan")
        )

        val error = repository.getReport("gone").error()

        assertTrue(error.message!!.contains("Laporan pelanggaran tidak ditemukan"))
        assertEquals(ViolationErrorKind.REPORT_NOT_FOUND, ViolationErrorKind.of(error.code))
    }

    @Test
    fun `a success flag of false is an error, not an empty list`() = runTest {
        coEvery { api.getViolations(any(), any(), any(), any(), any(), any()) } returns
            Response.success(listResponse().copy(success = false, message = "Gagal"))

        assertEquals("Gagal", repository.getReports(ReportsAll, 1, 20).error().message)
    }

    @Test
    fun `an empty body is reported, not crashed on`() = runTest {
        coEvery { api.getViolation("vr_3") } returns Response.success<ViolationResponse>(null)

        assertEquals(ViolationErrors.EMPTY_RESPONSE, repository.getReport("vr_3").error().message)
    }

    @Test
    fun `a payload with no readable report is a parse error`() = runTest {
        coEvery { api.getViolation("vr_3") } returns Response.success(ViolationResponse(success = true, result = null))

        assertEquals(ViolationErrors.PARSE_ERROR, repository.getReport("vr_3").error().message)
    }

    @Test
    fun `types come back active only`() = runTest {
        coEvery { api.getViolationTypes(any(), any(), any()) } returns Response.success(typesResponse())

        val types = (repository.getActiveTypes() as Resource.Success).data!!

        assertEquals(listOf("vt_2", "vt_1"), types.map { it.id })
        coVerify { api.getViolationTypes("true", 1, 1000) }
    }

    @Test
    fun `students are searched by the trimmed term, blank meaning none`() = runTest {
        coEvery { api.getStudentOptions(any()) } returns Response.success(studentOptionsResponse())

        val options = (repository.searchStudents("  andi ") as Resource.Success).data!!
        repository.searchStudents("   ")

        assertEquals(2, options.size)
        coVerify { api.getStudentOptions("andi") }
        coVerify { api.getStudentOptions(null) }
    }

    @Test
    fun `a filed report comes back pending data from the server`() = runTest {
        coEvery { api.createViolation(any()) } returns Response.success(201, detailResponse())

        val report = (repository.createReport(create) as Resource.Success).data!!

        assertEquals("vr_3", report.id)
    }

    @Test
    fun `each refusal on create keeps its code and the field the form shows it under`() = runTest {
        val cases = listOf(
            Triple("E-540004", "violationTypeId", ViolationErrorKind.TYPE_INACTIVE),
            Triple("E-540014", "date", ViolationErrorKind.DATE_IN_FUTURE),
            Triple("E-540013", "photos", ViolationErrorKind.PHOTO_INVALID),
            Triple("E-540006", "studentIds", ViolationErrorKind.STUDENT_NOT_FOUND),
            Triple("E-100026", "_root", ViolationErrorKind.UPLOAD_PAYLOAD_REJECTED)
        )

        cases.forEach { (code, field, kind) ->
            coEvery { api.createViolation(any()) } returns failed(400, errorBody(code, field, "Pesan $code"))

            val error = repository.createReport(create).error()

            assertEquals(kind, ViolationErrorKind.of(error.code))
            assertTrue(error.message!!.contains("Pesan $code"))
            if (field != "_root") {
                assertEquals(listOf(FieldError(field, "Pesan $code")), error.fieldErrors.map { FieldError(it.field, it.message.substringBefore(" (")) })
            } else {
                assertTrue(error.fieldErrors.isEmpty())
            }
        }
    }

    @Test
    fun `a code with the legacy prefix is recognised too`() {
        assertEquals(ViolationErrorKind.TYPE_INACTIVE, ViolationErrorKind.of("CR-540004"))
        assertNull(ViolationErrorKind.of("E-999999"))
        assertNull(ViolationErrorKind.of(null))
    }

    @Test
    fun `create is never retried after a dropped connection`() = runTest {
        coEvery { api.createViolation(any()) } throws IOException("reset")

        val error = repository.createReport(create).error()

        assertTrue(error.isOffline)
        assertEquals(ViolationErrors.CONNECTION_ERROR, error.message)
        coVerify(exactly = 1) { api.createViolation(any()) }
    }

    @Test
    fun `a 204 delete with no body is a success`() = runTest {
        coEvery { api.deleteViolation("vr_1") } returns Response.success(204, Unit)

        assertTrue(repository.deleteReport("vr_1") is Resource.Success)
    }

    @Test
    fun `deleting a decided report is refused with the server message`() = runTest {
        coEvery { api.deleteViolation("vr_2") } returns failed(
            400,
            errorBody("E-540009", "_root", "Laporan yang sudah ditinjau tidak dapat dihapus")
        )

        val error = repository.deleteReport("vr_2").error()

        assertTrue(error.message!!.contains("Laporan yang sudah ditinjau tidak dapat dihapus"))
        assertEquals(ViolationErrorKind.REVIEWED_LOCKED, ViolationErrorKind.of(error.code))
        assertFalse(error.isOffline)
    }

    @Test
    fun `deleting someone else's report keeps the delete wording of the server`() = runTest {
        coEvery { api.deleteViolation("vr_x") } returns failed(
            403,
            errorBody("E-540008", "_root", "Hanya pelapor yang dapat menghapus laporan pelanggaran ini")
        )

        val error = repository.deleteReport("vr_x").error()

        assertTrue(error.message!!.contains("Hanya pelapor yang dapat menghapus"))
    }

    @Test
    fun `a failure with no envelope falls back to the status`() = runTest {
        coEvery { api.deleteViolation("vr_1") } returns failed(502, "<html>bad gateway</html>")

        assertEquals("Terjadi kesalahan: 502", repository.deleteReport("vr_1").error().message)
    }

    @Test
    fun `approve sends APPROVED with no note and is never retried`() = runTest {
        val sent = slot<ReviewViolationRequest>()
        coEvery { api.reviewViolation("vr_1", capture(sent)) } returns Response.success(200, Unit)

        assertTrue(repository.reviewReport("vr_1", ViolationReview.Approve) is Resource.Success)
        assertEquals(ReviewViolationRequest(status = "APPROVED", note = null), sent.captured)

        coEvery { api.reviewViolation("vr_1", any()) } throws IOException("reset")
        assertTrue(repository.reviewReport("vr_1", ViolationReview.Approve).error().isOffline)
        coVerify(exactly = 2) { api.reviewViolation("vr_1", any()) }
    }

    @Test
    fun `reject sends REJECTED with the note`() = runTest {
        val sent = slot<ReviewViolationRequest>()
        coEvery { api.reviewViolation("vr_1", capture(sent)) } returns Response.success(200, Unit)

        repository.reviewReport("vr_1", ViolationReview.Reject("Bukti kurang"))

        assertEquals(ReviewViolationRequest(status = "REJECTED", note = "Bukti kurang"), sent.captured)
    }

    @Test
    fun `a report decided by someone else is E-540007`() = runTest {
        coEvery { api.reviewViolation("vr_1", any()) } returns failed(
            400,
            errorBody("E-540007", "status", "Tidak dapat meninjau laporan dengan status APPROVED")
        )

        val error = repository.reviewReport("vr_1", ViolationReview.Approve).error()

        assertEquals(ViolationErrorKind.REVIEW_NOT_PENDING, ViolationErrorKind.of(error.code))
        assertTrue(error.message!!.contains("Tidak dapat meninjau laporan"))
    }

    private companion object {
        val ReportsAll = ViolationReportFilter()
    }
}
