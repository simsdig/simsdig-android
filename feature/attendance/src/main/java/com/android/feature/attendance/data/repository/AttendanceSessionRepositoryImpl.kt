package com.android.feature.attendance.data.repository

import com.android.core.common.Resource
import com.android.feature.attendance.data.remote.AttendanceSessionApiService
import com.android.feature.attendance.data.remote.dto.VerifyAttendanceSessionRequestDto
import com.android.feature.attendance.domain.model.VerifyAttendanceSessionResult
import com.android.feature.attendance.domain.repository.AttendanceSessionRepository
import retrofit2.HttpException
import java.io.IOException

class AttendanceSessionRepositoryImpl(
    private val apiService: AttendanceSessionApiService
) : AttendanceSessionRepository {

    override suspend fun verifySession(sessionId: String, payload: String): Resource<VerifyAttendanceSessionResult> {
        return try {
            val response = apiService.verifySession(sessionId, VerifyAttendanceSessionRequestDto(payload))

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val message = body.result?.message ?: body.message ?: "Presensi pelajaran berhasil dicatat"
            Resource.Success(VerifyAttendanceSessionResult(message = message))
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }
}
