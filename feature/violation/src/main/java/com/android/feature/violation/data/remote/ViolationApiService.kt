package com.android.feature.violation.data.remote

import com.android.feature.violation.data.remote.dto.AchievementOptionsResponse
import com.android.feature.violation.data.remote.dto.ClassOptionsResponse
import com.android.feature.violation.data.remote.dto.CreatePointReductionRequest
import com.android.feature.violation.data.remote.dto.CreateViolationRequest
import com.android.feature.violation.data.remote.dto.OwnViolationPointsResponse
import com.android.feature.violation.data.remote.dto.PointReductionResponse
import com.android.feature.violation.data.remote.dto.ReviewViolationRequest
import com.android.feature.violation.data.remote.dto.StudentOptionsResponse
import com.android.feature.violation.data.remote.dto.StudentPointsDetailResponse
import com.android.feature.violation.data.remote.dto.StudentPointsResponse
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

    /** `manage:violation` only. Every student is listed, a clean record at 0, ranked highest total first. */
    @GET("api/violations/students")
    suspend fun getStudentPoints(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("search") search: String? = null,
        @Query("classId") classId: String? = null,
        @Query("atLimit") atLimit: String? = null
    ): Response<StudentPointsResponse>

    /**
     * The caller's own total, resolved from the session: no permission is checked and nothing names
     * the student. An account without a student record is refused with E-540015.
     */
    @GET("api/violations/me")
    suspend fun getOwnPoints(): Response<OwnViolationPointsResponse>

    @GET("api/violations/students/{studentId}")
    suspend fun getStudentPointsDetail(
        @Path("studentId") studentId: String
    ): Response<StudentPointsDetailResponse>

    @GET("api/violations/students/{studentId}/achievement-options")
    suspend fun getAchievementOptions(
        @Path("studentId") studentId: String
    ): Response<AchievementOptionsResponse>

    @POST("api/violations/students/{studentId}/reductions")
    suspend fun recordReduction(
        @Path("studentId") studentId: String,
        @Body request: CreatePointReductionRequest
    ): Response<PointReductionResponse>

    /**
     * Needs `read:class`, which a manager of violations may not hold: the rombel filter is then left out.
     * Every academic year comes back, and Core caps a page at 1000.
     */
    @GET("api/classes")
    suspend fun getClasses(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1000
    ): Response<ClassOptionsResponse>
}
