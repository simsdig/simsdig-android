package com.android.data.repository

import com.android.data.mapper.AttendanceMapper
import com.android.data.source.remote.retrofit.AttendanceApiService
import com.android.data.utils.ErrorMessages
import com.android.data.utils.retryWithBackoff
import com.android.domain.common.Resource
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.repository.AttendanceRepository
import retrofit2.HttpException
import java.io.IOException

class AttendanceRepositoryImpl(
    private val apiService: AttendanceApiService
) : AttendanceRepository {

    override suspend fun clockIn(request: ClockRequest): Resource<Attendance> {
        return try {
            val dto = AttendanceMapper.toRequest(request)
            val response = apiService.clockIn(dto)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val attendance = AttendanceMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)

            Resource.Success(attendance)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun clockOut(request: ClockRequest): Resource<Attendance> {
        return try {
            val dto = AttendanceMapper.toRequest(request)
            val response = apiService.clockOut(dto)

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val attendance = AttendanceMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)

            Resource.Success(attendance)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getAttendanceRecords(): Resource<List<Attendance>> {
        return try {
            val response = retryWithBackoff { apiService.getAttendanceRecords() }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val records = AttendanceMapper.toDomainList(body)
            Resource.Success(records)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }
}
