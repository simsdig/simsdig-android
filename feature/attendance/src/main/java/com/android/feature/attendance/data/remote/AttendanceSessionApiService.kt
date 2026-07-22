package com.android.feature.attendance.data.remote

import com.android.feature.attendance.data.remote.dto.VerifyAttendanceSessionRequestDto
import com.android.feature.attendance.data.remote.dto.VerifyAttendanceSessionResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path

interface AttendanceSessionApiService {

    @POST("api/attendance/sessions/{sessionId}/verify")
    suspend fun verifySession(
        @Path("sessionId") sessionId: String,
        @Body request: VerifyAttendanceSessionRequestDto
    ): Response<VerifyAttendanceSessionResponse>
}
