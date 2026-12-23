package com.android.feature.lms.data.remote

import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.core.assessment.data.dto.AppSwitchResultDto
import com.android.core.question.data.dto.AttemptAutosaveResultDto
import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.AssignmentDetailDto
import com.android.feature.lms.data.remote.dto.AssignmentDto
import com.android.feature.lms.data.remote.dto.AssignmentRosterEntryDto
import com.android.feature.lms.data.remote.dto.AssignmentSubmissionDto
import com.android.feature.lms.data.remote.dto.AttachmentDto
import com.android.feature.lms.data.remote.dto.CourseDto
import com.android.feature.lms.data.remote.dto.CreateSubmissionRequestDto
import com.android.feature.lms.data.remote.dto.LmsListResponse
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.MaterialDto
import com.android.feature.lms.data.remote.dto.PresignedRequestDto
import com.android.feature.lms.data.remote.dto.PresignedResponseDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDto
import com.android.feature.lms.data.remote.dto.QuizAttemptLocationRequestDto
import com.android.feature.lms.data.remote.dto.QuizAutosaveRequestDto
import com.android.feature.lms.data.remote.dto.QuizDto
import com.android.feature.lms.data.remote.dto.QuizStartRequestDto
import com.android.feature.lms.data.remote.dto.ReorderClassworkRequestDto
import com.android.feature.lms.data.remote.dto.TopicDto
import com.android.feature.lms.data.remote.dto.UpdateSubmissionRequestDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Backend cap for `limit` (larger is a 400). Always sent: the server default is 10, and a rombel
 * carries 12-16 mapel, so an unparameterised `GET /courses` silently drops the tail.
 */
internal const val MAX_PAGE_LIMIT = 1000

/**
 * Names this phone on the attempt routes of a quiz bound to one device (SG-724), the same id its start sends as
 * `deviceId`. A null value leaves the header out.
 */
internal const val DEVICE_ID_HEADER = "x-device-id"

interface LmsApiService {

    @GET("api/courses")
    suspend fun getCourses(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<LmsListResponse<CourseDto>>

    @GET("api/courses/{courseId}")
    suspend fun getCourseDetail(@Path("courseId") courseId: String): Response<LmsObjectResponse<CourseDto>>

    @GET("api/courses/{courseId}/materials")
    suspend fun getCourseMaterials(@Path("courseId") courseId: String): Response<LmsListResponse<MaterialDto>>

    // Backend allows PUT (mark complete) / DELETE (unmark) on this path — POST returns 405.
    @PUT("api/materials/{materialId}/completion")
    suspend fun markMaterialComplete(@Path("materialId") materialId: String): Response<Unit>

    @GET("api/courses/{courseId}/assignments")
    suspend fun getCourseAssignments(@Path("courseId") courseId: String): Response<LmsListResponse<AssignmentDto>>

    @GET("api/courses/{courseId}/topics")
    suspend fun getCourseTopics(@Path("courseId") courseId: String): Response<LmsListResponse<TopicDto>>

    @PATCH("api/courses/{courseId}/classwork/reorder")
    suspend fun reorderClasswork(
        @Path("courseId") courseId: String,
        @Body body: ReorderClassworkRequestDto,
    ): Response<Unit>

    @GET("api/assignments/{assignmentId}")
    suspend fun getAssignmentDetail(@Path("assignmentId") assignmentId: String): Response<LmsObjectResponse<AssignmentDetailDto>>

    @POST("api/presigned")
    suspend fun createPresigned(@Body body: PresignedRequestDto): Response<PresignedResponseDto>

    @GET("api/assignments/{assignmentId}/submissions")
    suspend fun getAssignmentSubmissions(
        @Path("assignmentId") assignmentId: String,
    ): Response<LmsListResponse<AssignmentRosterEntryDto>>

    // Idempotent: returns the existing DRAFT if there is one, 409 once it has been submitted. The
    // `@Body` is REQUIRED even when empty — the endpoint declares an application/json requestBody.
    @POST("api/assignments/{assignmentId}/submissions")
    suspend fun createSubmission(
        @Path("assignmentId") assignmentId: String,
        @Body body: CreateSubmissionRequestDto,
    ): Response<LmsObjectResponse<AssignmentSubmissionDto>>

    @PATCH("api/assignment-submissions/{submissionId}")
    suspend fun updateSubmission(
        @Path("submissionId") submissionId: String,
        @Body body: UpdateSubmissionRequestDto,
    ): Response<LmsObjectResponse<AssignmentSubmissionDto>>

    // 201 with the created attachment — its `id` is what DELETE below needs, so the response is read
    // rather than discarded. Max 10 per submission (E-160012).
    @POST("api/assignment-submissions/{submissionId}/attachments")
    suspend fun addSubmissionAttachment(
        @Path("submissionId") submissionId: String,
        @Body body: AddAttachmentRequestDto,
    ): Response<LmsObjectResponse<AttachmentDto>>

    @DELETE("api/submission-attachments/{attachmentId}")
    suspend fun deleteSubmissionAttachment(@Path("attachmentId") attachmentId: String): Response<Unit>

    @POST("api/assignment-submissions/{submissionId}/submit")
    suspend fun submitSubmission(
        @Path("submissionId") submissionId: String,
    ): Response<LmsObjectResponse<AssignmentSubmissionDto>>

    @POST("api/assignment-submissions/{submissionId}/unsubmit")
    suspend fun unsubmitSubmission(
        @Path("submissionId") submissionId: String,
    ): Response<LmsObjectResponse<AssignmentSubmissionDto>>

    @GET("api/courses/{courseId}/quizzes")
    suspend fun getCourseQuizzes(@Path("courseId") courseId: String): Response<LmsListResponse<QuizDto>>

    @GET("api/quizzes/{quizId}")
    suspend fun getQuizDetail(@Path("quizId") quizId: String): Response<LmsObjectResponse<QuizDto>>

    @GET("api/quizzes/{quizId}/attempts")
    suspend fun getQuizAttempts(@Path("quizId") quizId: String): Response<LmsListResponse<QuizAttemptDto>>

    // The body is optional server-side, but this app always names its surface (SG-245): a strict quiz
    // refuses a start without one (E-370026) and a wrong or missing code (E-370025). 409 when an
    // attempt is already IN_PROGRESS or maxAttempts is spent — resume instead of starting.
    @POST("api/quizzes/{quizId}/attempts")
    suspend fun startQuizAttempt(
        @Path("quizId") quizId: String,
        @Body body: QuizStartRequestDto,
    ): Response<LmsObjectResponse<QuizAttemptDetailDto>>

    @GET("api/quiz-attempts/{attemptId}")
    suspend fun getQuizAttempt(
        @Path("attemptId") attemptId: String,
        @Header(DEVICE_ID_HEADER) deviceId: String? = null,
    ): Response<LmsObjectResponse<QuizAttemptDetailDto>>

    @PATCH("api/quiz-attempts/{attemptId}")
    suspend fun saveQuizAnswers(
        @Path("attemptId") attemptId: String,
        @Body body: QuizAutosaveRequestDto,
        @Header(DEVICE_ID_HEADER) deviceId: String? = null,
    ): Response<LmsObjectResponse<AttemptAutosaveResultDto>>

    @POST("api/quiz-attempts/{attemptId}/submit")
    suspend fun submitQuizAttempt(
        @Path("attemptId") attemptId: String,
        @Header(DEVICE_ID_HEADER) deviceId: String? = null,
    ): Response<LmsObjectResponse<QuizAttemptDetailDto>>

    // One leave of a strict quiz (SG-245). Counts only while the quiz enforces integrity, locks (scored
    // like a submit) at appSwitchLimit, and answers 400 once the attempt is not open, except to a resend
    // of a reportId it has seen, which counts nothing and answers the current state (SG-307).
    @POST("api/quiz-attempts/{attemptId}/app-switch")
    suspend fun reportQuizAppSwitch(
        @Path("attemptId") attemptId: String,
        @Body body: AppSwitchReportBody,
        @Header(DEVICE_ID_HEADER) deviceId: String? = null,
    ): Response<LmsObjectResponse<AppSwitchResultDto>>

    // The position of whoever works a live attempt (SG-725): 204, and dropped on a quiz without `requireLocation`.
    @POST("api/quiz-attempts/{attemptId}/location")
    suspend fun reportQuizLocation(
        @Path("attemptId") attemptId: String,
        @Body body: QuizAttemptLocationRequestDto,
        @Header(DEVICE_ID_HEADER) deviceId: String? = null,
    ): Response<Unit>
}
