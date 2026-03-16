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
    operator fun invoke(): Flow<Resource<List<Attendance>>> = flow {
        emit(Resource.Loading())
        val result = attendanceRepository.getAttendanceRecords()
        Log.d("GetAttendanceRecordsUseCase", "Result: $result")
        emit(result)
    }
}
