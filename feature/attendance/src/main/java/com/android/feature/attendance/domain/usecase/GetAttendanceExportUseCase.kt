package com.android.feature.attendance.domain.usecase

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.android.feature.attendance.domain.repository.AttendanceRepository
import java.time.YearMonth

class GetAttendanceExportUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    suspend operator fun invoke(month: YearMonth): Resource<AttendancePersonalExport> =
        attendanceRepository.getExportRows(month)
}
