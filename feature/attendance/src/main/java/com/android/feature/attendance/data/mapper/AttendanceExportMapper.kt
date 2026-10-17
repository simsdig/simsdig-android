package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.AttendanceExportDayDto
import com.android.feature.attendance.data.remote.dto.AttendanceExportRowsResponse
import com.android.feature.attendance.domain.model.AttendanceExportDay
import com.android.feature.attendance.domain.model.AttendanceExportSchool
import com.android.feature.attendance.domain.model.AttendanceExportSummary
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.google.gson.JsonElement

/** `/me/export/rows` to [AttendancePersonalExport]. */
internal object AttendanceExportMapper {

    /**
     * Null when the answer is off the contract: no result, no period, or a minutes cell that is
     * neither a number nor empty. Printing such a cell as empty would put a wrong total in a file the
     * school hands on, so the download fails instead, as iOS's decode does.
     */
    fun toDomain(response: AttendanceExportRowsResponse): AttendancePersonalExport? {
        val result = response.result ?: return null
        val from = result.from?.takeIf { it.isNotBlank() } ?: return null
        val to = result.to?.takeIf { it.isNotBlank() } ?: return null
        val days = result.days.orEmpty().map { it.toDomain() ?: return null }
        val school = result.school
        val summary = result.summary
        val counts = summary?.counts
        return AttendancePersonalExport(
            school = AttendanceExportSchool(
                name = school?.name.orEmpty(),
                address = school?.address?.takeIf { it.isNotBlank() },
                timeZone = school?.timeZone.orEmpty()
            ),
            from = from,
            to = to,
            days = days,
            summary = AttendanceExportSummary(
                name = summary?.name ?: days.firstOrNull()?.name.orEmpty(),
                present = counts?.present ?: 0,
                officialDuty = counts?.officialDuty ?: 0,
                dispensation = counts?.dispensation ?: 0,
                leave = counts?.leave ?: 0,
                excused = counts?.excused ?: 0,
                sick = counts?.sick ?: 0,
                absent = counts?.absent ?: 0,
                obligedDays = summary?.obligedDays ?: 0,
                lateMinutes = summary?.lateMinutes ?: 0,
                earlyLeaveMinutes = summary?.earlyLeaveMinutes ?: 0,
                attendancePercent = summary?.attendancePercent
            )
        )
    }

    private fun AttendanceExportDayDto.toDomain(): AttendanceExportDay? {
        val late = minutes(lateMinutes) ?: return null
        val early = minutes(earlyLeaveMinutes) ?: return null
        return AttendanceExportDay(
            name = name.orEmpty(),
            className = className.orEmpty(),
            nisn = nisn.orEmpty(),
            jobTitle = jobTitle.orEmpty(),
            gtkNumber = gtkNumber.orEmpty(),
            employmentStatus = employmentStatus.orEmpty(),
            date = date.orEmpty(),
            status = status.orEmpty(),
            checkInAt = checkInAt.orEmpty(),
            checkOutAt = checkOutAt.orEmpty(),
            lateMinutes = late.value,
            earlyLeaveMinutes = early.value,
            note = note.orEmpty()
        )
    }

    /** A read minutes cell, so an empty one (a null value) is told apart from one off the contract (null itself). */
    private class Minutes(val value: Int?)

    private fun minutes(cell: JsonElement?): Minutes? {
        if (cell == null || cell.isJsonNull) return Minutes(null)
        if (!cell.isJsonPrimitive) return null
        val primitive = cell.asJsonPrimitive
        return when {
            primitive.isNumber -> primitive.asNumber.toDouble().takeIf { it % 1.0 == 0.0 }?.let { Minutes(it.toInt()) }
            primitive.isString && primitive.asString.isEmpty() -> Minutes(null)
            else -> null
        }
    }
}
