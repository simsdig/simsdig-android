package com.android.feature.extracurricular.data.remote

import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMemberResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMembershipListResponse
import com.android.feature.extracurricular.data.remote.dto.MemberPayload
import com.android.feature.extracurricular.data.remote.dto.ReviewMemberPayload
import com.android.feature.extracurricular.data.remote.dto.UpdateExtracurricularPayload
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Every list route defaults to limit=10 (cap 1000): without the limit these in-memory screens lose clubs past the tenth. */
private const val MAX_PAGE_LIMIT = 1000

interface ExtracurricularApiService {

    @GET("api/extracurriculars/browse")
    suspend fun getBrowse(
        @Query("search") search: String? = null,
        @Query("sortBy") sortBy: String? = "title",
        @Query("sortOrder") sortOrder: String? = "asc",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<ExtracurricularListResponse>

    @GET("api/extracurriculars")
    suspend fun getExtracurriculars(
        @Query("search") search: String? = null,
        @Query("sortBy") sortBy: String? = "title",
        @Query("sortOrder") sortOrder: String? = "asc",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<ExtracurricularListResponse>

    @GET("api/extracurriculars/browse/{slug}")
    suspend fun getBrowseDetail(@Path("slug") slug: String): Response<ExtracurricularDetailResponse>

    @GET("api/extracurriculars/{id}")
    suspend fun getExtracurricularById(@Path("id") id: String): Response<ExtracurricularDetailResponse>

    @POST("api/extracurriculars/{id}/join")
    suspend fun join(@Path("id") id: String): Response<ExtracurricularMemberResponse>

    @GET("api/extracurriculars/me")
    suspend fun getMyMemberships(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<ExtracurricularMembershipListResponse>

    // Gated on `own:extracurricular`, narrowed by the server to the advised club (`assertCanManage`), so the app compares advisorId before offering them.

    /** Rejects with 400 if the row is no longer PENDING. */
    @POST("api/extracurriculars/{id}/members/{memberId}/review")
    suspend fun reviewMember(
        @Path("id") id: String,
        @Path("memberId") memberId: String,
        @Body payload: ReviewMemberPayload,
    ): Response<ExtracurricularMemberResponse>

    @POST("api/extracurriculars/{id}/members")
    suspend fun addMember(
        @Path("id") id: String,
        @Body payload: MemberPayload,
    ): Response<ExtracurricularMemberResponse>

    @PATCH("api/extracurriculars/{id}/members/{memberId}")
    suspend fun updateMember(
        @Path("id") id: String,
        @Path("memberId") memberId: String,
        @Body payload: MemberPayload,
    ): Response<ExtracurricularMemberResponse>

    @DELETE("api/extracurriculars/{id}/members/{memberId}")
    suspend fun removeMember(
        @Path("id") id: String,
        @Path("memberId") memberId: String,
    ): Response<ExtracurricularMemberResponse>

    @PATCH("api/extracurriculars/{id}")
    suspend fun updateExtracurricular(
        @Path("id") id: String,
        @Body payload: UpdateExtracurricularPayload,
    ): Response<ExtracurricularDetailResponse>
}
