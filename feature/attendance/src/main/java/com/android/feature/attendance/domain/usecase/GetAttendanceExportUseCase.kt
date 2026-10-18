package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.android.feature.attendance.domain.repository.AttendanceRepository
import java.time.YearMonth

/** The caller's own [YearMonth] as the rows the history's download lays out (KB SG-A-12 rule 70). */
class GetAttendanceExportUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    suspend operator fun invoke(month: YearMonth): Resource<AttendancePersonalExport> =
        attendanceRepository.getExportRows(month)
}
