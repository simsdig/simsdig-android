package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.AttendanceExportRowsResponse
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `/me/export/rows` as the server sends it (`openapi/components/schemas/attendance-export-*.json` in
 * `akhmadqasim/core`), read through the same Gson the app parses with.
 */
class AttendanceExportMapperTest {

    private val gson = Gson()

    private fun read(json: String) = AttendanceExportMapper.toDomain(gson.fromJson(json, AttendanceExportRowsResponse::class.java))

    private fun payload(lateMinutes: String = "12", earlyLeaveMinutes: String = "\"\"") = """
        {
          "success": true,
          "message": "OK",
          "meta": {},
          "errors": [],
          "result": {
            "school": { "name": "SMAN 1 Samarinda", "address": "Jl. Drs. H. Anang Hasyim", "timeZone": "Asia/Makassar" },
            "from": "2026-09-01",
            "to": "2026-09-30",
            "days": [
              {
                "userId": "clz1usr0001", "name": "Malik", "className": "-", "nisn": "-", "jobTitle": "Guru",
                "gtkNumber": "198001012005011001", "employmentStatus": "PNS", "date": "2026-09-01",
                "status": "Hadir", "checkInAt": "07:12", "checkOutAt": "",
                "lateMinutes": $lateMinutes, "earlyLeaveMinutes": $earlyLeaveMinutes, "note": "Lupa presensi pulang"
              }
            ],
            "summary": {
              "userId": "clz1usr0001", "name": "Malik",
              "counts": { "PRESENT": 20, "OFFICIAL_DUTY": 1, "DISPENSATION": 0, "LEAVE": 0, "EXCUSED": 1, "SICK": 0, "ABSENT": 0 },
              "obligedDays": 22, "lateMinutes": 45, "earlyLeaveMinutes": 60, "attendancePercent": 90.91
            }
          }
        }
    """.trimIndent()

    @Test
    fun `a whole month maps with its header, its rows and its totals`() {
        val export = read(payload())!!

        assertEquals("SMAN 1 Samarinda", export.school.name)
        assertEquals("Asia/Makassar", export.school.timeZone)
        assertEquals("2026-09-01", export.from)
        assertEquals("2026-09-30", export.to)
        val day = export.days.single()
        assertEquals("Malik", day.name)
        assertEquals("07:12", day.checkInAt)
        assertEquals("", day.checkOutAt)
        assertEquals(12, day.lateMinutes)
        assertNull(day.earlyLeaveMinutes)
        assertEquals(20, export.summary.present)
        assertEquals(1, export.summary.officialDuty)
        assertEquals(22, export.summary.obligedDays)
        assertEquals(90.91, export.summary.attendancePercent!!, 0.0)
    }

    @Test
    fun `an empty minutes cell is nothing to report, not zero`() {
        val day = read(payload(lateMinutes = "\"\""))!!.days.single()

        assertNull(day.lateMinutes)
    }

    /** Printing such a cell as empty would put a wrong total in a file the school hands on. */
    @Test
    fun `a minutes cell off the contract fails the whole month`() {
        assertNull(read(payload(lateMinutes = "\"12 menit\"")))
        assertNull(read(payload(earlyLeaveMinutes = "1.5")))
    }

    @Test
    fun `an answer with no result or no period is unusable`() {
        assertNull(read("""{"success": true, "result": null}"""))
        assertNull(read("""{"success": true, "result": {"from": "2026-09-01", "days": []}}"""))
    }

    @Test
    fun `a school with no address prints none, and nothing obliged has no percentage`() {
        val json = payload()
            .replace("\"address\": \"Jl. Drs. H. Anang Hasyim\"", "\"address\": null")
            .replace("\"attendancePercent\": 90.91", "\"attendancePercent\": null")

        val export = read(json)!!

        assertNull(export.school.address)
        assertNull(export.summary.attendancePercent)
    }
}
