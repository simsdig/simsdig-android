package com.android.feature.lms.data.remote

import com.android.core.assessment.data.dto.AppSwitchResultDto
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
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Backend cap for `limit` on every paginated list route (`PaginationQuerySchema`); anything larger
 * is a 400. Sent explicitly because the server default is `10` — a rombel carries 12–16 mapel, so
 * an unparameterised `GET /courses` silently drops the tail. The LMS lists filter in memory and are
 * bounded by a class's timetable, so one maxed-out page replaces a load-more flow.
 */
internal const val MAX_PAGE_LIMIT = 1000

/**
 * LMS endpoints. Relative `api/...` paths inherit the shared base URL + bearer auth + dynamic
 * host-rewrite because the instance is created from the shared `named("retrofit")` Retrofit.
 */
interface LmsApiService {

    @GET("api/courses")
    suspend fun getCourses(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
    ): Response<LmsListResponse<CourseDto>>

    @GET("api/courses/{courseId}")
    suspend fun getCourseDetail(@Path("courseId") courseId: String): Response<LmsObjectResponse<CourseDto>>

    // Returns full material objects (incl. content/attachments); material detail is picked from this
    // list by id because the backend exposes no single-material GET.
    @GET("api/courses/{courseId}/materials")
    suspend fun getCourseMaterials(@Path("courseId") courseId: String): Response<LmsListResponse<MaterialDto>>

    // Backend allows PUT (mark complete) / DELETE (unmark) on this path — POST returns 405.
    @PUT("api/materials/{materialId}/completion")
    suspend fun markMaterialComplete(@Path("materialId") materialId: String): Response<Unit>

    @GET("api/courses/{courseId}/assignments")
    suspend fun getCourseAssignments(@Path("courseId") courseId: String): Response<LmsListResponse<AssignmentDto>>

    // Titles + order for the classwork topicId groups (materials/assignments carry topicId only).
    @GET("api/courses/{courseId}/topics")
    suspend fun getCourseTopics(@Path("courseId") courseId: String): Response<LmsListResponse<TopicDto>>

    // Teacher-only (own:course/manage:course). Always returns result:null on success — pure
    // optimistic-update-with-revert-on-failure, nothing to reconcile.
    @PATCH("api/courses/{courseId}/classwork/reorder")
    suspend fun reorderClasswork(
        @Path("courseId") courseId: String,
        @Body body: ReorderClassworkRequestDto,
    ): Response<Unit>

    @GET("api/assignments/{assignmentId}")
    suspend fun getAssignmentDetail(@Path("assignmentId") assignmentId: String): Response<LmsObjectResponse<AssignmentDetailDto>>

    // ---- Submission write flow ----

    @POST("api/presigned")
    suspend fun createPresigned(@Body body: PresignedRequestDto): Response<PresignedResponseDto>

    // A student gets exactly one entry — their own submission — with `student` null. It is the only
    // source of the student's own attachments/feedback: `assignment.mySubmission` is a summary.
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

    // The student's written answer. Only `textContent` is patchable, and only while the submission is
    // DRAFT/RETURNED and its window is open — otherwise 400 (E-160003 / E-160004). Since SG-237 a
    // RETURNED submission stays open past the deadline; a DRAFT closes there unless allowLate.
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

    // 204. Lives under its own top-level collection, not under the submission — the attachment id
    // alone identifies it, and the server re-derives ownership from it.
    @DELETE("api/submission-attachments/{attachmentId}")
    suspend fun deleteSubmissionAttachment(@Path("attachmentId") attachmentId: String): Response<Unit>

    // Same window as the PATCH above (E-160004 when closed). Stored LATE past the deadline, and on a
    // resubmit after a return only when the returned hand-in was itself late.
    @POST("api/assignment-submissions/{submissionId}/submit")
    suspend fun submitSubmission(
        @Path("submissionId") submissionId: String,
    ): Response<LmsObjectResponse<AssignmentSubmissionDto>>

    // Withdraw a turn-in back to DRAFT. Bodiless by contract. Server-side it is strictly narrower than
    // submit: SUBMITTED only (never LATE/GRADED/RETURNED, E-160010) and never past `dueAt` — allowLate
    // buys extra time to submit, not to take it back.
    @POST("api/assignment-submissions/{submissionId}/unsubmit")
    suspend fun unsubmitSubmission(
        @Path("submissionId") submissionId: String,
    ): Response<LmsObjectResponse<AssignmentSubmissionDto>>

    // ---- Quiz (kuis) ----

    // Visible to enrolled students (submit:coursework) and course teachers (own:course) alike; a
    // student's rows carry myAttemptCount/myLastAttempt, a teacher's carry null for both.
    @GET("api/courses/{courseId}/quizzes")
    suspend fun getCourseQuizzes(@Path("courseId") courseId: String): Response<LmsListResponse<QuizDto>>

    @GET("api/quizzes/{quizId}")
    suspend fun getQuizDetail(@Path("quizId") quizId: String): Response<LmsObjectResponse<QuizDto>>

    // A student gets only their own attempts; a teacher gets the whole roster's.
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
    ): Response<LmsObjectResponse<QuizAttemptDetailDto>>

    // Upserts only the answers in the body (dirty-only autosave); 204, no content back.
    @PATCH("api/quiz-attempts/{attemptId}")
    suspend fun saveQuizAnswers(
        @Path("attemptId") attemptId: String,
        @Body body: QuizAutosaveRequestDto,
    ): Response<Unit>

    // Bodiless: it grades whatever is already stored server-side, so answers must be flushed first.
    @POST("api/quiz-attempts/{attemptId}/submit")
    suspend fun submitQuizAttempt(
        @Path("attemptId") attemptId: String,
    ): Response<LmsObjectResponse<QuizAttemptDetailDto>>

    // One leave of a strict quiz (SG-245). Bodiless; counts only while the quiz enforces integrity,
    // locks (scored like a submit) at appSwitchLimit, and answers 400 once the attempt is not open.
    @POST("api/quiz-attempts/{attemptId}/app-switch")
    suspend fun reportQuizAppSwitch(
        @Path("attemptId") attemptId: String,
    ): Response<LmsObjectResponse<AppSwitchResultDto>>
}
