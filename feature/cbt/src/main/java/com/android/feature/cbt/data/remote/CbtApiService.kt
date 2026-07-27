package com.android.feature.cbt.data.remote

import com.android.feature.cbt.data.remote.dto.CbtListResponse
import com.android.feature.cbt.data.remote.dto.ExamMeItemDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface CbtApiService {

    /** List My Exams. Requires `take:exam`; DRAFT exams never appear. */
    @GET("api/exams/me")
    suspend fun getMyExams(
        @Query("page") page: Int? = null,
        @Query("limit") limit: Int? = null,
    ): Response<CbtListResponse<ExamMeItemDto>>
}
