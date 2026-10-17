package com.android.feature.attendance.data.repository

import android.util.Log
import com.android.core.common.Resource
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

/**
 * @param offlineCache where the last config, the last week and every month of history read are kept
 * for the signed-in account, so the screens open offline (KB SG-A-12 rules 99 to 104).
 * @param readClock both phone clocks, taken the moment a config arrives — see [CachedAttendanceConfig].
 */
class AttendanceRepositoryImpl(
    private val apiService: AttendanceApiService,
    private val offlineCache: AttendanceOfflineCache,
    private val readClock: () -> ClockReading
) : AttendanceRepository {

    private companion object {
        const val TAG = "AttendanceRepository"

        /** `/me/history` refuses a larger page; a month is at most 31 rows. */
        const val MONTH_PAGE_SIZE = 100
    }

    /**
     * A transport failure (no network, timeout) is tagged `isOffline`: it is the one failure the
     * screen may answer from the saved copy. A refusal, or an empty or unreadable answer, is not.
     */
    override suspend fun getConfig(): Resource<AttendanceConfig> {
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

    override suspend fun getSavedConfig(): SavedAttendanceConfig? {
        val saved = load(AttendanceOfflineCache.Entry.CONFIG, CachedAttendanceConfig::class.java) ?: return null
        val response = saved.response ?: return null
        // Mapped by the same function as a fresh answer, so a saved one is drawn exactly as it was.
        val config = AttendanceMapper.toDomain(response) ?: return null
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
        // Mapped by the same function as a fresh answer, so a saved week is drawn exactly as it was.
        return AttendanceMapper.toDomain(saved)
    }

    /** A transport failure is tagged `isOffline`, as [getConfig]'s is. Only an answer that maps is saved. */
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

    /**
     * A transport failure is tagged `isOffline`, as [getConfig]'s is.
     *
     * @param onAnswer handed every answer the server accepted, before it is mapped.
     */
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

    /**
     * Replaces a saved copy. A copy that cannot be written is logged and passed over: the answer
     * itself arrived, and the screen showing it must not fail because the phone could not keep it.
     */
    private suspend fun save(entry: String, value: Any) {
        try {
            offlineCache.write(entry, value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not save the offline copy of $entry", e)
        }
    }

    /** A saved copy, or null — one that cannot be read is logged and treated as never saved. */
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

    /**
     * Not retried: a submission writes rows, and unlike a punch it carries no idempotency key, so a
     * second attempt after a response that was lost on the way back would be refused (or write the
     * days again) rather than answered as itself. The reader resubmits by hand instead.
     */
    override suspend fun submit(request: AttendanceSubmissionRequest): Resource<List<AttendanceRecord>> {
        return try {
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

    /**
     * 204 on success, so there is no body to read — a successful status is the whole answer.
     *
     * Not retried: a DELETE that landed but lost its answer would be retried into E-170056 ("no
     * submission on this date") and reported as a failure of the cancel that just worked.
     */
    override suspend fun cancelSubmission(date: String): Resource<Unit> {
        return try {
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

    /**
     * Retried like a punch — the tap carries an idempotency key, so an attempt that already landed
     * answers `alreadyRecorded` instead of writing a second event. Never queued offline, though: the
     * server judges a periodic tap by its own clock, so a late delivery would count for the wrong
     * period, and the schema has no offline fields to say otherwise.
     */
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

    /**
     * Retried like the other reads: it writes nothing. A refusal carries the server's own words, so
     * a month with no day for the caller (E-170032) says so rather than reading as a server error.
     */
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
