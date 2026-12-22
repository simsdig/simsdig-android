package com.android.feature.attendance.data.repository

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.time.SchoolTimeZone
import com.android.feature.attendance.data.local.AttendanceOfflineCache
import com.android.feature.attendance.data.local.CachedAttendanceConfig
import com.android.feature.attendance.data.mapper.AttendanceExportMapper
import com.android.feature.attendance.data.mapper.AttendanceMapper
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendancePunchRequestDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.PeriodicTapResult
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.domain.usecase.ClockReading
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate
import java.time.YearMonth

class AttendanceRepositoryImpl(
    private val apiService: AttendanceApiService,
    private val offlineCache: AttendanceOfflineCache,
    private val readClock: () -> ClockReading,
    private val schoolTimeZone: SchoolTimeZone
) : AttendanceRepository {

    private companion object {
        const val TAG = "AttendanceRepository"

        const val MONTH_PAGE_SIZE = 100
    }

    /**
     * A failed read, whatever the reason, still reports the zone the last config carried: the zone
     * outlives this process only in that copy, and other features decide the school's day by it.
     */
    override suspend fun getConfig(): Resource<AttendanceConfig> =
        readConfig().also { if (it is Resource.Error) recallSchoolZone() }

    private suspend fun recallSchoolZone() {
        val saved = load(AttendanceOfflineCache.Entry.CONFIG, CachedAttendanceConfig::class.java) ?: return
        schoolTimeZone.onSchoolZone(saved.response?.result?.timeZone)
    }

    private suspend fun readConfig(): Resource<AttendanceConfig> {
        return try {
            val response = retryWithBackoff { apiService.getConfig() }
            val receivedAt = readClock()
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
            schoolTimeZone.onSchoolZone(body.result?.timeZone)
            save(AttendanceOfflineCache.Entry.CONFIG, CachedAttendanceConfig.of(body, receivedAt))
            Resource.Success(config)
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR, isOffline = true)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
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
     * A connectivity failure is tagged isOffline so the punch can be queued; retry is safe because the idempotency key
     * makes a landed attempt return the same record.
     */
    private suspend fun punch(
        request: AttendancePunchRequest,
        call: suspend (AttendancePunchRequestDto) -> Response<AttendanceRecordResponse>
    ): Resource<AttendanceRecord> {
        return try {
            val dto = AttendanceMapper.toRequestDto(request)
            val response = retryWithBackoff { call(dto) }
            if (!response.isSuccessful) {
                val raw = response.errorBody()?.string()
                return Resource.Error(
                    ErrorMessages.httpErrorWithDetail(response.code(), raw),
                    isUnauthorized = response.code() == 401,
                    isRefused = ApiErrorEnvelope.isRefusal(response.code(), raw),
                    code = ApiErrorEnvelope.parse(raw).code
                )
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR, isRefused = true)
            }
            val record = AttendanceMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(record)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getSavedConfig(): SavedAttendanceConfig? {
        val saved = load(AttendanceOfflineCache.Entry.CONFIG, CachedAttendanceConfig::class.java) ?: return null
        val response = saved.response ?: return null
        val config = AttendanceMapper.toDomain(response) ?: return null
        schoolTimeZone.onSchoolZone(response.result?.timeZone)
        return SavedAttendanceConfig(config = config, receivedAt = saved.receivedAt)
    }

    override suspend fun getHistory(
        page: Int,
        limit: Int,
        from: String?,
        to: String?
    ): Resource<List<AttendanceRecord>> = readHistory(page, limit, from, to)

    override suspend fun getMonthHistory(month: YearMonth): Resource<List<AttendanceRecord>> {
        val entry = AttendanceOfflineCache.Entry.historyMonth(month)
        val result = readHistory(
            page = 1,
            limit = MONTH_PAGE_SIZE,
            from = month.atDay(1).toString(),
            to = month.atEndOfMonth().toString(),
            onAnswer = { body -> save(entry, body) }
        )
        if (result !is Resource.Error || !result.isOffline) return result

        val saved = load(entry, AttendanceRecordListResponse::class.java) ?: return result
        return Resource.Success(AttendanceMapper.toDomainList(saved))
    }

    override suspend fun getWeek(from: LocalDate, to: LocalDate): Resource<AttendanceWeek> {
        val result = readWeek(from, to)
        if (result !is Resource.Error || !result.isOffline) return result

        val saved = getSavedWeek() ?: return result
        return Resource.Success(saved)
    }

    override suspend fun getSavedWeek(): AttendanceWeek? {
        val saved = load(AttendanceOfflineCache.Entry.WEEK, AttendanceWeekResponse::class.java) ?: return null
        return AttendanceMapper.toDomain(saved)?.also { schoolTimeZone.onSchoolZone(saved.result?.timeZone) }
    }

    private suspend fun readWeek(from: LocalDate, to: LocalDate): Resource<AttendanceWeek> {
        return try {
            val response = retryWithBackoff { apiService.getWeek(from.toString(), to.toString()) }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            val week = AttendanceMapper.toDomain(body) ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            schoolTimeZone.onSchoolZone(body.result?.timeZone)
            save(AttendanceOfflineCache.Entry.WEEK, body)
            Resource.Success(week)
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR, isOffline = true)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    private suspend fun readHistory(
        page: Int,
        limit: Int,
        from: String?,
        to: String?,
        onAnswer: suspend (AttendanceRecordListResponse) -> Unit = {}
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
            onAnswer(body)
            Resource.Success(AttendanceMapper.toDomainList(body))
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR, isOffline = true)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    /** A copy that cannot be written is logged and passed over; the screen must not fail because it could not be kept. */
    private suspend fun save(entry: String, value: Any) {
        try {
            offlineCache.write(entry, value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not save the offline copy of $entry", e)
        }
    }

    /** A saved copy, or null when unreadable. */
    private suspend fun <T : Any> load(entry: String, type: Class<T>): T? {
        return try {
            offlineCache.read(entry, type)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not read the offline copy of $entry", e)
            null
        }
    }

    override suspend fun submit(request: AttendanceSubmissionRequest): Resource<List<AttendanceRecord>> {
        return try {
            // Not retried: a second attempt after a lost response would be refused or write a duplicate.
            val response = apiService.submit(AttendanceMapper.toRequestDto(request))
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
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun cancelSubmission(date: String): Resource<Unit> {
        return try {
            // Not retried: a DELETE that landed but lost its answer would be retried into E-170056.
            val response = apiService.cancelSubmission(date)
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            Resource.Success(Unit)
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    /** Never queued offline: the server judges a periodic tap by its own clock, so a late delivery would count for the wrong period. */
    override suspend fun periodicTap(request: PeriodicTapRequest): Resource<PeriodicTapResult> {
        return try {
            val response = retryWithBackoff { apiService.periodicTap(AttendanceMapper.toRequestDto(request)) }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            val result = AttendanceMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(result)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getExportRows(month: YearMonth): Resource<AttendancePersonalExport> {
        return try {
            val response = retryWithBackoff { apiService.getExportRows(month.toString()) }
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(ErrorMessages.httpErrorWithDetail(response.code(), msg))
            }
            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR)
            }
            val export = AttendanceExportMapper.toDomain(body)
                ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(export)
        } catch (e: SocketTimeoutException) {
            Resource.Error(ErrorMessages.TIMEOUT_ERROR, isOffline = true)
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: CancellationException) {
            throw e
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
