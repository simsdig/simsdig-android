package com.android.feature.violation.data.mapper

import com.android.feature.violation.USER_ID
import com.android.feature.violation.data.remote.dto.ViolationReportDto
import com.android.feature.violation.detailResponse
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.listResponse
import com.android.feature.violation.studentOptionsResponse
import com.android.feature.violation.typesResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ViolationMapperTest {

    @Test
    fun `a listed report keeps every field of the payload`() {
        val response = listResponse()
        val report = ViolationMapper.toReport(response.result!![0])!!

        assertEquals("vr_1", report.id)
        assertEquals(LocalDate.of(2026, 11, 3), report.date)
        assertEquals(ViolationStatus.PENDING, report.status)
        assertEquals("Terlambat masuk kelas", report.description)
        assertEquals(listOf("violations/a.jpg", "violations/b.png"), report.photos)
        assertEquals(USER_ID, report.reportedById)
        assertEquals("Bu Rina", report.reporterName)
        assertNull(report.reviewerName)
        assertEquals("vt_1", report.type.id)
        assertEquals("Terlambat", report.type.name)
        assertEquals(5, report.type.points)
        assertEquals(listOf("stu_1", "stu_2"), report.students.map { it.id })
        assertEquals("X IPA 1", report.students[0].className)
        assertNull(report.students[1].className)
        assertNull(report.students[0].points)
    }

    @Test
    fun `a rejected report carries its note, reviewer and decision time, and tolerates a deleted reporter`() {
        val report = ViolationMapper.toReport(listResponse().result!![1])!!

        assertEquals(ViolationStatus.REJECTED, report.status)
        assertEquals("Bukti kurang jelas", report.reviewNote)
        assertEquals("Pak Waka", report.reviewerName)
        assertNull(report.reportedById)
        assertNull(report.reporterName)
        assertNull(report.description)
        assertTrue(report.students.isEmpty())
    }

    @Test
    fun `the page is read from meta and says whether more remain`() {
        val response = listResponse()
        val items = response.result!!.mapNotNull(ViolationMapper::toReport)

        val page = ViolationMapper.toPage(items, response.meta, requestedPage = 1)

        assertEquals(1, page.page)
        assertEquals(3, page.total)
        assertEquals(2, page.items.size)
        assertTrue(page.hasMore)
    }

    @Test
    fun `without meta the page falls back to what was asked for and reports no more`() {
        val page = ViolationMapper.toPage(emptyList<ViolationReport>(), null, requestedPage = 2)

        assertEquals(2, page.page)
        assertFalse(page.hasMore)
    }

    @Test
    fun `an approved detail shows the points snapshotted per student`() {
        val report = ViolationMapper.toReport(detailResponse().result)!!

        assertEquals(ViolationStatus.APPROVED, report.status)
        assertEquals(LocalDate.of(2026, 11, 2), report.date)
        assertEquals(50, report.students.single().points)
        assertEquals("Citra Dewi", report.students.single().name)
    }

    @Test
    fun `a report with an unknown status or no readable day is dropped, never guessed`() {
        val base = listResponse().result!![0]!!

        assertNull(ViolationMapper.toReport(base.copy(status = "ARCHIVED")))
        assertNull(ViolationMapper.toReport(base.copy(date = "soon")))
        assertNull(ViolationMapper.toReport(base.copy(id = " ")))
        assertNull(ViolationMapper.toReport(ViolationReportDto()))
    }

    @Test
    fun `only active types survive, with their weight`() {
        val types = ViolationMapper.toTypes(typesResponse().result)

        assertEquals(listOf("vt_2", "vt_1"), types.map { it.id })
        assertEquals(40, types[0].points)
    }

    @Test
    fun `student options map name, nisn and class`() {
        val options = ViolationMapper.toStudentOptions(studentOptionsResponse().result)

        assertEquals(2, options.size)
        assertEquals("0012345678", options[0].nisn)
        assertEquals("X IPA 1", options[0].className)
        assertNull(options[1].className)
    }

    @Test
    fun `the request sends the day as a calendar date, trims the note and drops duplicate students`() {
        val request = ViolationMapper.toRequest(
            CreateViolationReport(
                violationTypeId = "vt_1",
                studentIds = listOf("stu_1", "stu_1", "stu_2"),
                date = LocalDate.of(2026, 11, 3),
                description = "  ",
                photoKeys = listOf("core/staging/VIOLATION/k.jpg")
            )
        )

        assertEquals("2026-11-03", request.date)
        assertEquals(listOf("stu_1", "stu_2"), request.studentIds)
        assertNull(request.description)
        assertEquals(listOf("core/staging/VIOLATION/k.jpg"), request.photos)
    }
}
