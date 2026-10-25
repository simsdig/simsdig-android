package com.android.feature.cbt.data.remote

import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.feature.cbt.data.remote.dto.CbtListResponse
import com.android.feature.cbt.data.remote.dto.CbtObjectResponse
import com.android.feature.cbt.data.remote.dto.ExamAppSwitchResultDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptAutosaveRequestDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDetailDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptLocationRequestDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptStartRequestDto
import com.android.feature.cbt.data.remote.dto.ExamDetailDto
import com.android.feature.cbt.data.remote.dto.ExamIntegrityViolationRequestDto
import com.android.feature.cbt.data.remote.dto.ExamIntegrityViolationResultDto
import com.android.feature.cbt.data.remote.dto.ExamMeItemDto
import com.android.feature.cbt.data.remote.dto.ExamMicrophoneStateDto
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface CbtApiService {

    @GET("api/exams/me")
    suspend fun getMyExams(
        @Query("page") page: Int? = null,
        @Query("limit") limit: Int? = null,
    ): Response<CbtListResponse<ExamMeItemDto>>

    /** Guard order ends with device binding (409), then Play Integrity (AND-66). See CbtErrors.attemptStartMessage. */
    @POST("api/exams/{examId}/attempts")
    suspend fun startExamAttempt(
        @Path("examId") examId: String,
        @Body body: ExamAttemptStartRequestDto,
    ): Response<CbtObjectResponse<ExamAttemptDto>>

    @GET("api/exams/{examId}")
    suspend fun getExamDetail(
        @Path("examId") examId: String,
    ): Response<CbtObjectResponse<ExamDetailDto>>

    @GET("api/exam-attempts/{attemptId}")
    suspend fun getExamAttempt(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamAttemptDetailDto>>

    @PATCH("api/exam-attempts/{attemptId}")
    suspend fun saveExamAnswers(
        @Path("attemptId") attemptId: String,
        @Body body: ExamAttemptAutosaveRequestDto,
    ): Response<Unit>

    @POST("api/exam-attempts/{attemptId}/submit")
    suspend fun submitExamAttempt(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamAttemptDetailDto>>

    @POST("api/exam-attempts/{attemptId}/app-switch")
    suspend fun reportAppSwitch(
        @Path("attemptId") attemptId: String,
        @Body body: AppSwitchReportBody,
    ): Response<CbtObjectResponse<ExamAppSwitchResultDto>>

    /** Raw JPEG, max 4MB. 403 means `cameraMode` is OFF: capture disabled, not an error. */
    @POST("api/exam-attempts/{attemptId}/camera")
    suspend fun uploadCameraFrame(
        @Path("attemptId") attemptId: String,
        @Body body: RequestBody,
    ): Response<Unit>

    @GET("api/exam-attempts/{attemptId}/mic")
    suspend fun getMicrophoneState(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamMicrophoneStateDto>>

    @POST("api/exam-attempts/{attemptId}/audio")
    suspend fun uploadAudioChunk(
        @Path("attemptId") attemptId: String,
        @Body body: RequestBody,
    ): Response<Unit>

    @POST("api/exam-attempts/{attemptId}/location")
    suspend fun reportExamLocation(
        @Path("attemptId") attemptId: String,
        @Body body: ExamAttemptLocationRequestDto,
    ): Response<Unit>

    @POST("api/exam-attempts/{attemptId}/integrity-violation")
    suspend fun reportIntegrityViolation(
        @Path("attemptId") attemptId: String,
        @Body body: ExamIntegrityViolationRequestDto,
    ): Response<CbtObjectResponse<ExamIntegrityViolationResultDto>>
}
