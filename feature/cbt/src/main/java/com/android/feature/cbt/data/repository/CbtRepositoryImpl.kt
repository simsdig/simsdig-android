package com.android.feature.cbt.data.repository

import com.android.core.common.Resource
import com.android.feature.cbt.data.mapper.ExamMappers
import com.android.feature.cbt.data.remote.CbtApiService
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.repository.CbtRepository
import retrofit2.HttpException
import java.io.IOException

class CbtRepositoryImpl(
    private val apiService: CbtApiService,
) : CbtRepository {

    // Short-lived cache so returning to the list right after leaving an exam doesn't refetch.
    private var cache: List<Exam>? = null
    private var cacheTimestamp: Long = 0L
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun getMyExams(forceRefresh: Boolean): Resource<List<Exam>> {
        if (!forceRefresh) {
            cache?.takeIf { isFresh() }?.let { return Resource.Success(it) }
        }

        return try {
            val response = retryWithBackoff { apiService.getMyExams(limit = MAX_PAGE_SIZE) }

            if (!response.isSuccessful) {
                return Resource.Error(
                    CbtErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(CbtErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: CbtErrors.UNEXPECTED_ERROR)
            }

            val exams = ExamMappers.toDomainList(body.result)
            cache = exams
            cacheTimestamp = System.currentTimeMillis()

            Resource.Success(exams)
        } catch (e: IOException) {
            Resource.Error(CbtErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CbtErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CbtErrors.UNEXPECTED_ERROR)
        }
    }

    private fun isFresh(): Boolean =
        (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration

    private companion object {
        const val MAX_PAGE_SIZE = 1000
    }
}
