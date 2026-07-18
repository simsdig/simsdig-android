package com.android.feature.extracurricular.data.remote

import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMemberResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularRecordResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ExtracurricularApiService {

    /** Public list of PUBLISHED clubs. Items include `id` (used for join) and `slug` (used for detail). */
    @GET("api/public/extracurriculars")
    suspend fun getExtracurriculars(
        @Query("search") search: String? = null,
        @Query("sortBy") sortBy: String? = "title",
        @Query("sortOrder") sortOrder: String? = "asc",
        @Query("limit") limit: Int? = 100,
    ): Response<ExtracurricularListResponse>

    /** Public detail by slug (APPROVED members only). */
    @GET("api/public/extracurriculars/{slug}")
    suspend fun getExtracurricularDetail(@Path("slug") slug: String): Response<ExtracurricularDetailResponse>

    /** Authenticated student requests to join. No body; current user inferred from session. */
    @POST("api/extracurriculars/{id}/join")
    suspend fun join(@Path("id") id: String): Response<ExtracurricularMemberResponse>

    /**
     * Authenticated full record. Used ONLY (best-effort) to detect the current user's membership
     * status on load; may be forbidden for students, in which case membership is treated as unknown.
     */
    @GET("api/extracurriculars/{id}")
    suspend fun getRecord(@Path("id") id: String): Response<ExtracurricularRecordResponse>
}
