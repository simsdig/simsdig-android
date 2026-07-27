package com.android.feature.cbt.data.remote

import com.android.feature.cbt.data.remote.dto.CbtListResponse
import com.android.feature.cbt.data.remote.dto.CbtObjectResponse
import com.android.feature.cbt.data.remote.dto.ExamAttemptDetailDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptStartRequestDto
import com.android.feature.cbt.data.remote.dto.ExamDetailDto
import com.android.feature.cbt.data.remote.dto.ExamMeItemDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface CbtApiService {

    /** List My Exams. Requires `take:exam`; DRAFT exams never appear. */
    @GET("api/exams/me")
    suspend fun getMyExams(
        @Query("page") page: Int? = null,
        @Query("limit") limit: Int? = null,
    ): Response<CbtListResponse<ExamMeItemDto>>

    /**
     * Start (or, on the already-bound device, resume) an exam attempt. Guard order: roster (404),
     * PUBLISHED + schedule window (400), passcode (400, first start only), surface (403), device
     * binding (409, checked last). See CbtErrors.attemptStartMessage for the client-side mapping.
     */
    @POST("api/exams/{examId}/attempts")
    suspend fun startExamAttempt(
        @Path("examId") examId: String,
        @Body body: ExamAttemptStartRequestDto,
    ): Response<CbtObjectResponse<ExamAttemptDto>>

    /**
     * Full exam content for the pre-start detail screen. Requires `take:exam` and roster membership
     * (403 otherwise); `passcode` and `questions` are always stripped for a student.
     */
    @GET("api/exams/{examId}")
    suspend fun getExamDetail(
        @Path("examId") examId: String,
    ): Response<CbtObjectResponse<ExamDetailDto>>

    /**
     * The exam-taking runner's data source (AND-49): the attempt's shuffled questions and answers
     * saved so far. `answerKey`/`points` are always null for the student who owns the attempt.
     */
    @GET("api/exam-attempts/{attemptId}")
    suspend fun getExamAttempt(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamAttemptDetailDto>>
}
