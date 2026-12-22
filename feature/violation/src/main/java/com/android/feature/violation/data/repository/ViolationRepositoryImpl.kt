package com.android.feature.violation.data.repository

import com.android.core.common.Resource
import com.android.feature.violation.data.mapper.ViolationMapper
import com.android.feature.violation.data.remote.ViolationApiService
import com.android.feature.violation.data.remote.dto.OwnViolationPointsResponse
import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.domain.model.StudentPointsFilter
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationType
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ViolationRepositoryImpl(
    private val apiService: ViolationApiService
) : ViolationRepository {

    override suspend fun getReports(
        filter: ViolationReportFilter,
        page: Int,
        limit: Int
    ): Resource<ViolationPage<ViolationReport>> = execute(
        retry = true,
        request = {
            apiService.getViolations(
                page = page,
                limit = limit,
                search = filter.effectiveSearch,
                status = filter.status?.wire,
                from = filter.from?.toString(),
                to = filter.to?.toString()
            )
        }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        val items = body.result.orEmpty().mapNotNull(ViolationMapper::toReport)
        Resource.Success(ViolationMapper.toPage(items, body.meta, page))
    }

    override suspend fun getReport(violationId: String): Resource<ViolationReport> = execute(
        retry = true,
        request = { apiService.getViolation(violationId) },
        failure = { code, body -> ViolationErrors.detailFailure(code, body) }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        ViolationMapper.toReport(body.result)?.let { Resource.Success(it) }
            ?: Resource.Error(ViolationErrors.PARSE_ERROR)
    }

    override suspend fun getActiveTypes(): Resource<List<ViolationType>> = execute(
        retry = true,
        request = { apiService.getViolationTypes() }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        Resource.Success(ViolationMapper.toTypes(body.result))
    }

    override suspend fun searchStudents(search: String?): Resource<List<StudentOption>> = execute(
        retry = true,
        request = { apiService.getStudentOptions(search = search?.trim()?.takeIf { it.isNotEmpty() }) }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        Resource.Success(ViolationMapper.toStudentOptions(body.result))
    }

    // Never retried: a POST that timed out may already have filed the report, and a retry would file it twice.
    override suspend fun createReport(report: CreateViolationReport): Resource<ViolationReport> = execute(
        retry = false,
        request = { apiService.createViolation(ViolationMapper.toRequest(report)) }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        ViolationMapper.toReport(body.result)?.let { Resource.Success(it) }
            ?: Resource.Error(ViolationErrors.PARSE_ERROR)
    }

    override suspend fun deleteReport(violationId: String): Resource<Unit> =
        sendWithoutBody { apiService.deleteViolation(violationId) }

    // Never retried, like createReport: a timed-out decision may already have landed.
    override suspend fun reviewReport(violationId: String, review: ViolationReview): Resource<Unit> =
        sendWithoutBody { apiService.reviewViolation(violationId, ViolationMapper.toReviewRequest(review)) }

    override suspend fun getStudentPoints(
        filter: StudentPointsFilter,
        page: Int,
        limit: Int
    ): Resource<ViolationPage<StudentPoints>> = execute(
        retry = true,
        request = {
            apiService.getStudentPoints(
                page = page,
                limit = limit,
                search = filter.effectiveSearch,
                classId = filter.classId?.takeIf { it.isNotBlank() },
                atLimit = if (filter.atLimitOnly) "true" else null
            )
        }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        val items = body.result.orEmpty().mapNotNull(ViolationMapper::toStudentPoints)
        Resource.Success(ViolationMapper.toPage(items, body.meta, page))
    }

    override suspend fun getStudentPointsDetail(studentId: String): Resource<StudentPointsDetail> = execute(
        retry = true,
        request = { apiService.getStudentPointsDetail(studentId) }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        ViolationMapper.toStudentPointsDetail(body.result)?.let { Resource.Success(it) }
            ?: Resource.Error(ViolationErrors.PARSE_ERROR)
    }

    /** E-540015 also reaches a student account whose student record was deleted; it hides the card, as on the web. */
    override suspend fun getOwnPoints(): Resource<OwnViolationPoints?> {
        val result = execute<OwnViolationPointsResponse, OwnViolationPoints?>(
            retry = true,
            request = { apiService.getOwnPoints() }
        ) { body ->
            if (body.success != true) return@execute unexpected(body.message)
            ViolationMapper.toOwnPoints(body.result)?.let { Resource.Success(it) }
                ?: Resource.Error(ViolationErrors.PARSE_ERROR)
        }
        val notAStudent = result is Resource.Error && ViolationErrorKind.of(result.code) == ViolationErrorKind.NOT_A_STUDENT
        return if (notAStudent) Resource.Success(null) else result
    }

    override suspend fun getAchievementOptions(studentId: String): Resource<List<AchievementOption>> = execute(
        retry = true,
        request = { apiService.getAchievementOptions(studentId) }
    ) { body ->
        if (body.success != true) return@execute unexpected(body.message)
        Resource.Success(ViolationMapper.toAchievementOptions(body.result))
    }

    // Not retried here: the form keeps its idempotency key, so the user's own retry is the safe one.
    override suspend fun recordReduction(studentId: String, reduction: NewPointReduction): Resource<Unit> = execute(
        retry = false,
        request = { apiService.recordReduction(studentId, ViolationMapper.toReductionRequest(reduction)) }
    ) { body ->
        if (body.success != true) unexpected(body.message) else Resource.Success(Unit)
    }

    /** Every page, not the first: a menu cut at one page would hide a rombel with nothing to say so. */
    override suspend fun getClassOptions(): Resource<List<ClassOption>> {
        val collected = mutableListOf<ClassOption>()
        var page = 1
        while (page <= MAX_CLASS_PAGES) {
            var rows = 0
            var total: Int? = null
            val result = execute(
                retry = true,
                request = { apiService.getClasses(page = page) }
            ) { body ->
                if (body.success != true) return@execute unexpected(body.message)
                rows = body.result.orEmpty().size
                total = body.meta?.total
                Resource.Success(ViolationMapper.toClassOptions(body.result))
            }
            if (result !is Resource.Success) return result
            collected += result.data.orEmpty()
            val seen = rows + (page - 1) * CLASS_PAGE_SIZE
            if (rows < CLASS_PAGE_SIZE || total?.let { seen >= it } == true) break
            page++
        }
        return Resource.Success(collected.distinctBy { it.id })
    }

    private suspend fun sendWithoutBody(request: suspend () -> Response<Unit>): Resource<Unit> {
        return try {
            val response = request()
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                ViolationErrors.failure(response.code(), response.errorBody()?.string())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            offline()
        } catch (e: HttpException) {
            Resource.Error(ViolationErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ViolationErrors.UNEXPECTED_ERROR)
        }
    }

    private suspend fun <R, T> execute(
        retry: Boolean,
        request: suspend () -> Response<R>,
        failure: (Int, String?) -> Resource.Error<T> = { code, body -> ViolationErrors.failure(code, body) },
        transform: (R) -> Resource<T>
    ): Resource<T> {
        return try {
            val response = if (retry) retryWithBackoff(block = request) else request()

            if (!response.isSuccessful) {
                return failure(response.code(), response.errorBody()?.string())
            }

            val body = response.body() ?: return Resource.Error(ViolationErrors.EMPTY_RESPONSE)
            transform(body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            offline()
        } catch (e: HttpException) {
            Resource.Error(ViolationErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ViolationErrors.UNEXPECTED_ERROR)
        }
    }

    private fun <T> unexpected(message: String?): Resource<T> =
        Resource.Error(message ?: ViolationErrors.UNEXPECTED_ERROR)

    private fun <T> offline(): Resource<T> =
        Resource.Error(ViolationErrors.CONNECTION_ERROR, isOffline = true)
}

private const val CLASS_PAGE_SIZE = 1000
private const val MAX_CLASS_PAGES = 10

private suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T
): T {
    var currentDelay = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}
