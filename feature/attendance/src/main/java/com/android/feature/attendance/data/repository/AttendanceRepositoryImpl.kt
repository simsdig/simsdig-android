package com.android.feature.attendance.data.repository

import com.android.core.common.Resource
import com.android.feature.attendance.data.mapper.AttendanceMapper
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendancePunchRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.repository.AttendanceRepository
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class AttendanceRepositoryImpl(
    private val apiService: AttendanceApiService
) : AttendanceRepository {

    override suspend fun getConfig(): Resource<AttendanceConfig> {
        return try {
            val response = retryWithBackoff { apiService.getConfig() }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            val config = AttendanceMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(config)
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun checkIn(request: AttendancePunchRequest): Resource<AttendanceRecord> =
        punch(request) { apiService.checkIn(it) }

    override suspend fun checkOut(request: AttendancePunchRequest): Resource<AttendanceRecord> =
        punch(request) { apiService.checkOut(it) }

    /**
     * Unlike every other call here, a connectivity failure is NOT retried-then-swallowed into a
     * generic error — it's tagged `isOffline = true` so the ViewModel can queue the punch for
     * offline replay instead of just showing an error (the punch carries an idempotency key, so
     * the retry-with-backoff below is safe: a retried attempt that actually landed server-side
     * just returns the same record again).
     */
    private suspend fun punch(
        request: AttendancePunchRequest,
        call: suspend (AttendancePunchRequestDto) -> Response<AttendanceRecordResponse>
    ): Resource<AttendanceRecord> {
        return try {
            val dto = AttendanceMapper.toRequestDto(request)
            val response = retryWithBackoff { call(dto) }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            val record = AttendanceMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(record)
        } catch (e: IOException) {
            // Deliberately NOT split into a timeout branch like the read calls above: a punch that
            // timed out may or may not have landed, and the only safe answer to that is the offline
            // queue — which replays under the same `clientRequestId`, so a punch the server already
            // has comes back as itself rather than as a second arrival. Naming the timeout here
            // would trade a punch that eventually lands for a nicer sentence.
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getHistory(
        page: Int,
        limit: Int,
        from: String?,
        to: String?
    ): Resource<List<AttendanceRecord>> {
        return try {
            val response = retryWithBackoff { apiService.getHistory(page, limit, from, to) }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            Resource.Success(AttendanceMapper.toDomainList(body))
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getRecap(from: String, to: String): Resource<AttendanceRecap> {
        return try {
            val response = retryWithBackoff { apiService.getRecap(from, to) }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            val recap = AttendanceMapper.toRecapDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(recap)
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }
}
