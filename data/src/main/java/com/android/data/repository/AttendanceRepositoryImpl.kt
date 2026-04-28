package com.android.data.repository

import android.util.Log
import com.android.data.mapper.AttendanceMapper
import com.android.data.source.remote.retrofit.AttendanceApiService
import com.android.data.utils.ErrorMessages
import com.android.data.utils.retryWithBackoff
import com.android.domain.common.Resource
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceSummary
import com.android.domain.model.attendance.AttendanceSettings
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.repository.AttendanceRepository
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AttendanceRepositoryImpl(
    private val apiService: AttendanceApiService
) : AttendanceRepository {

    companion object {
        private const val TAG = "AttendanceRepo"
    }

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
            val dto = AttendanceMapper.toRequest(request.copy(status = null))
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

    override suspend fun getAttendanceRecords(
        page: Int,
        limit: Int,
        month: Int?,
        year: Int?
    ): Resource<List<Attendance>> {
        return try {
            val response = retryWithBackoff {
                apiService.getAttendanceRecords(page, limit, month, year)
            }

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

    override suspend fun getTodayAttendance(): Resource<Attendance?> {
        return try {
            val response = retryWithBackoff { apiService.getTodayAttendance() }

            Log.d(TAG, "getTodayAttendance: HTTP ${response.code()}")

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                Log.e(TAG, "getTodayAttendance: FAILED - code=${response.code()}, error=$msg")
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
            if (body == null) {
                Log.w(TAG, "getTodayAttendance: body is NULL, trying history fallback")
                return fallbackFromHistory()
            }

            Log.d(TAG, "getTodayAttendance: success=${body.success}, result=${body.result}, message=${body.message}")

            if (body.success != true) {
                Log.w(TAG, "getTodayAttendance: success != true, message=${body.message}")
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val attendance = AttendanceMapper.toDomain(body)

            if (attendance != null) {
                Log.d(TAG, "getTodayAttendance: OK id=${attendance.id}, status=${attendance.status}, checkIn=${attendance.checkInAt}")
                return Resource.Success(attendance)
            }

            // Primary endpoint returned null result — fallback to history
            Log.w(TAG, "getTodayAttendance: result null from /today, trying history fallback")
            fallbackFromHistory()
        } catch (e: IOException) {
            Log.e(TAG, "getTodayAttendance: IOException", e)
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Log.e(TAG, "getTodayAttendance: HttpException code=${e.code()}", e)
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Log.e(TAG, "getTodayAttendance: Exception", e)
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    /**
     * Fallback: fetch attendance history and find today's record by date.
     * Used when GET /api/attendance/today returns null result.
     */
    private suspend fun fallbackFromHistory(): Resource<Attendance?> {
        return try {
            val historyResponse = retryWithBackoff { apiService.getAttendanceRecords() }

            if (!historyResponse.isSuccessful) {
                Log.w(TAG, "fallbackFromHistory: history request failed code=${historyResponse.code()}")
                return Resource.Success(null)
            }

            val historyBody = historyResponse.body()
            if (historyBody == null || historyBody.success != true) {
                Log.w(TAG, "fallbackFromHistory: history body null or not success")
                return Resource.Success(null)
            }

            val records = AttendanceMapper.toDomainList(historyBody)
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

            val todayRecord = records.find { record ->
                record.date?.startsWith(todayStr) == true
            }

            if (todayRecord != null) {
                Log.d(TAG, "fallbackFromHistory: FOUND today's record id=${todayRecord.id}, status=${todayRecord.status}")
            } else {
                Log.d(TAG, "fallbackFromHistory: no record for $todayStr in ${records.size} history items")
            }

            Resource.Success(todayRecord)
        } catch (e: Exception) {
            Log.e(TAG, "fallbackFromHistory: failed", e)
            Resource.Success(null)
        }
    }

    override suspend fun getAttendanceSummary(): Resource<AttendanceSummary> {
        return try {
            val response = retryWithBackoff { apiService.getAttendanceSummary() }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            val summary = AttendanceMapper.toSummaryDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)

            Resource.Success(summary)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getAttendanceSettings(userType: String?): Resource<AttendanceSettings> {
        return try {
            val response = retryWithBackoff { apiService.getAttendanceSettings() }
            Log.d(TAG, "getAttendanceSettings: HTTP ${response.code()}, userType=$userType")

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                Log.e(TAG, "getAttendanceSettings: FAILED - code=${response.code()}, error=$msg")
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: run {
                    Log.e(TAG, "getAttendanceSettings: body is NULL")
                    return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
                }

            if (body.success != true) {
                Log.w(TAG, "getAttendanceSettings: success != true, message=${body.message}")
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }

            Log.d(TAG, "getAttendanceSettings: raw result=${body.result}")
            val settings = AttendanceMapper.toSettingsDomain(body, userType)
                ?: run {
                    Log.e(TAG, "getAttendanceSettings: mapper returned NULL")
                    return Resource.Error(ErrorMessages.PARSE_ERROR)
                }

            Log.d(
                TAG,
                "getAttendanceSettings: mapped timezone=${settings.timezone}, " +
                        "checkOutEnd=${settings.checkOutEnd}, " +
                        "lateTolerance=${settings.lateToleranceMinutes}, " +
                        "scheduleCount=${settings.schedule.size}"
            )

            Resource.Success(settings)
        } catch (e: IOException) {
            Log.e(TAG, "getAttendanceSettings: IOException", e)
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Log.e(TAG, "getAttendanceSettings: HttpException code=${e.code()}", e)
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Log.e(TAG, "getAttendanceSettings: Exception", e)
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }
}
