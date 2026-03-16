package com.android.domain.usecase.attendance

import android.util.Log
import com.android.domain.common.Resource
import com.android.domain.model.attendance.Attendance
import com.android.domain.repository.AttendanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetAttendanceRecordsUseCase(
    private val attendanceRepository: AttendanceRepository
) {
    operator fun invoke(
        page: Int = 1,
        limit: Int = 10,
        month: Int? = null,
        year: Int? = null
    ): Flow<Resource<List<Attendance>>> = flow {
        emit(Resource.Loading())
        val result = attendanceRepository.getAttendanceRecords(page, limit, month, year)
        Log.d("GetAttendanceRecordsUseCase", "Result: $result")
        emit(result)
    }
}
