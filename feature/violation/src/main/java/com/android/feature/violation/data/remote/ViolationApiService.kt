package com.android.feature.violation.data.remote

import com.android.feature.violation.data.remote.dto.CreateViolationRequest
import com.android.feature.violation.data.remote.dto.ReviewViolationRequest
import com.android.feature.violation.data.remote.dto.StudentOptionsResponse
import com.android.feature.violation.data.remote.dto.ViolationResponse
import com.android.feature.violation.data.remote.dto.ViolationTypesResponse
import com.android.feature.violation.data.remote.dto.ViolationsResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ViolationApiService {

    /** Core scopes this to the caller's own reports unless they hold `manage:violation`; there is no `mine` flag. */
    @GET("api/violations")
    suspend fun getViolations(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("search") search: String? = null,
        @Query("status") status: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ViolationsResponse>

    @GET("api/violations/{violationId}")
    suspend fun getViolation(
        @Path("violationId") violationId: String
    ): Response<ViolationResponse>

    @GET("api/violations/student-options")
    suspend fun getStudentOptions(
        @Query("search") search: String? = null
    ): Response<StudentOptionsResponse>

    @GET("api/violation-types")
    suspend fun getViolationTypes(
        @Query("isActive") isActive: String? = "true",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1000
    ): Response<ViolationTypesResponse>

    @POST("api/violations")
    suspend fun createViolation(
        @Body request: CreateViolationRequest
    ): Response<ViolationResponse>

    /** Only the outcome matters here: the detail reloads afterwards to show the decision and the reviewer. */
    @POST("api/violations/{violationId}/review")
    suspend fun reviewViolation(
        @Path("violationId") violationId: String,
        @Body request: ReviewViolationRequest
    ): Response<Unit>

    /** Answers 204 with no body, so there is nothing to parse on success. */
    @DELETE("api/violations/{violationId}")
    suspend fun deleteViolation(
        @Path("violationId") violationId: String
    ): Response<Unit>
}
