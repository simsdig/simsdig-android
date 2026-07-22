package com.android.feature.attendance.domain.repository

import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.VerifyAttendanceSessionResult

interface AttendanceSessionRepository {

    suspend fun verifySession(sessionId: String, payload: String): Resource<VerifyAttendanceSessionResult>
}
