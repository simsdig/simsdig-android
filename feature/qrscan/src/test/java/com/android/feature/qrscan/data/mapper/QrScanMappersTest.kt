package com.android.feature.qrscan.data.mapper

import com.android.feature.qrscan.data.remote.dto.CourseAttendanceScanDto
import com.android.feature.qrscan.data.remote.dto.QrScanResultDto
import com.android.feature.qrscan.domain.model.CourseAttendanceStatus
import com.android.feature.qrscan.domain.model.QrScanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The mapper is where an older app meets a newer server. A type it does not know must come out as
 * [QrScanResult.Unsupported] — never an exception — or Core cannot ship a QR feature without
 * everyone updating first.
 */
class QrScanMappersTest {

    @Test
    fun `a course attendance result maps to its typed model`() {
        val result = QrScanResultDto(
            type = "ca",
            courseAttendance = CourseAttendanceScanDto(
                attendanceId = "att_1",
                sessionId = "ses_1",
                courseId = "crs_1",
                courseTitle = "Matematika X-1",
                date = "2026-08-02",
                status = "PRESENT",
            ),
        ).toDomain()

        val attendance = result as QrScanResult.CourseAttendance
        assertEquals("ca", attendance.type)
        assertEquals("att_1", attendance.attendanceId)
        assertEquals("Matematika X-1", attendance.courseTitle)
        assertEquals(LocalDate.of(2026, 8, 2), attendance.date)
        assertEquals(CourseAttendanceStatus.PRESENT, attendance.status)
    }

    @Test
    fun `a date sent as a full timestamp still maps`() {
        val result = courseAttendance(date = "2026-08-02T00:00:00.000Z").toDomain()

        assertEquals(LocalDate.of(2026, 8, 2), (result as QrScanResult.CourseAttendance).date)
    }

    @Test
    fun `an unusable date maps to null rather than failing the whole result`() {
        val result = courseAttendance(date = "kemarin").toDomain()

        assertNull((result as QrScanResult.CourseAttendance).date)
    }

    @Test
    fun `a dispensation status maps to DISPENSATION and reads Dispensasi`() {
        val status = (courseAttendance(status = "DISPENSATION").toDomain() as QrScanResult.CourseAttendance).status

        assertEquals(CourseAttendanceStatus.DISPENSATION, status)
        assertEquals("Dispensasi", status.label)
    }

    @Test
    fun `every status Core sends decodes to its own label whatever its case`() {
        val labels = mapOf(
            "PRESENT" to "Hadir",
            "SICK" to "Sakit",
            "PERMIT" to "Izin",
            "ABSENT" to "Alpa",
            " present " to "Hadir",
            "dispensation" to "Dispensasi",
            " Dispensation " to "Dispensasi",
        )

        labels.forEach { (raw, label) ->
            assertEquals(raw, label, CourseAttendanceStatus.from(raw).label)
        }
    }

    @Test
    fun `an unknown status maps to UNKNOWN rather than failing`() {
        val result = courseAttendance(status = "EXCUSED_BY_SOMETHING_NEW").toDomain()

        assertEquals(CourseAttendanceStatus.UNKNOWN, (result as QrScanResult.CourseAttendance).status)
        assertEquals("Tercatat", result.status.label)
    }

    @Test
    fun `a missing status maps to UNKNOWN rather than failing`() {
        val result = courseAttendance(status = null).toDomain()

        assertEquals(CourseAttendanceStatus.UNKNOWN, (result as QrScanResult.CourseAttendance).status)
    }

    @Test
    fun `a type this build has never seen degrades to unsupported`() {
        val result = QrScanResultDto(type = "library-loan", courseAttendance = null).toDomain()

        assertEquals(QrScanResult.Unsupported("library-loan"), result)
    }

    @Test
    fun `a known type with no payload degrades to unsupported instead of a half-built card`() {
        val result = QrScanResultDto(type = "ca", courseAttendance = null).toDomain()

        assertTrue(result is QrScanResult.Unsupported)
    }

    @Test
    fun `a missing result object degrades to unsupported`() {
        assertTrue(null.toDomain() is QrScanResult.Unsupported)
        assertTrue(QrScanResultDto(type = null, courseAttendance = null).toDomain() is QrScanResult.Unsupported)
    }

    private fun courseAttendance(
        date: String? = "2026-08-02",
        status: String? = "PRESENT",
    ) = QrScanResultDto(
        type = "ca",
        courseAttendance = CourseAttendanceScanDto(
            attendanceId = "att_1",
            sessionId = "ses_1",
            courseId = "crs_1",
            courseTitle = "Matematika X-1",
            date = date,
            status = status,
        ),
    )
}
