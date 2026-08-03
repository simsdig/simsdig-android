package com.android.feature.cbt.data.remote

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

    /** List My Exams. Requires `take:exam`; DRAFT exams never appear. */
    @GET("api/exams/me")
    suspend fun getMyExams(
        @Query("page") page: Int? = null,
        @Query("limit") limit: Int? = null,
    ): Response<CbtListResponse<ExamMeItemDto>>

    /**
     * Start (or, on the already-bound device, resume) an exam attempt. Guard order: roster (404),
     * PUBLISHED + schedule window (400), passcode (400, first start only), surface (403), device
     * binding (409, checked last), then the Play Integrity verdict (403/400 with a `CR-3100xx`
     * code, AND-66) when the exam's `enforceIntegrity` is on. See CbtErrors.attemptStartMessage.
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

    /**
     * Autosave (AND-50): upserts only the answers in the body, keyed by `examQuestionId` — a partial
     * batch is safe to resend. 204 on success. Allowed only while IN_PROGRESS; 400 once submitted or
     * past `dueAt` outside a 30s grace window. See CbtErrors.saveAnswersErrorMessage.
     */
    @PATCH("api/exam-attempts/{attemptId}")
    suspend fun saveExamAnswers(
        @Path("attemptId") attemptId: String,
        @Body body: ExamAttemptAutosaveRequestDto,
    ): Response<Unit>

    /**
     * Finalizes an IN_PROGRESS attempt (AND-50); no body — it grades whatever answers were already
     * autosaved. 400 if already SUBMITTED/GRADED. See CbtErrors.submitErrorMessage.
     */
    @POST("api/exam-attempts/{attemptId}/submit")
    suspend fun submitExamAttempt(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamAttemptDetailDto>>

    /**
     * Reports that the student left the exam app (AND-51). No body; increments `appSwitchCount`
     * server-side and writes an APP_SWITCH audit event. A no-op (`locked: false`, count unchanged)
     * when the exam's `enforceIntegrity` is disabled. On reaching `appSwitchLimit` the attempt is
     * scored as a normal submit and parked LOCKED. Allowed only while IN_PROGRESS; 400 once
     * SUBMITTED/GRADED/LOCKED. See CbtErrors.appSwitchErrorMessage.
     */
    @POST("api/exam-attempts/{attemptId}/app-switch")
    suspend fun reportAppSwitch(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamAppSwitchResultDto>>

    /**
     * Uploads one webcam proctoring frame (AND-52): raw JPEG bytes (client crops to 720p 16:9,
     * high quality; the server does its own lossy compression), max 4MB. 204 on success. Only
     * while IN_PROGRESS and the exam's `cameraMode` is OPTIONAL or MANDATORY — 403 when OFF, which
     * the caller treats as "capture disabled", not an error. See CbtErrors.cameraFrameErrorMessage.
     */
    @POST("api/exam-attempts/{attemptId}/camera")
    suspend fun uploadCameraFrame(
        @Path("attemptId") attemptId: String,
        @Body body: RequestBody,
    ): Response<Unit>

    /**
     * Whether the committee currently has this attempt's microphone unmuted (AND-52). Polled by
     * the runner while IN_PROGRESS; recording only happens while `unmuted` is true.
     */
    @GET("api/exam-attempts/{attemptId}/mic")
    suspend fun getMicrophoneState(
        @Path("attemptId") attemptId: String,
    ): Response<CbtObjectResponse<ExamMicrophoneStateDto>>

    /**
     * Uploads one short microphone chunk (AND-52): raw `audio/webm` opus bytes, a few seconds.
     * 204 on success. Refused with 403 unless the committee currently has this attempt unmuted —
     * the caller treats that as "capture disabled", not an error. See CbtErrors.audioChunkErrorMessage.
     */
    @POST("api/exam-attempts/{attemptId}/audio")
    suspend fun uploadAudioChunk(
        @Path("attemptId") attemptId: String,
        @Body body: RequestBody,
    ): Response<Unit>

    /**
     * Re-reports the student's geolocation while taking the exam (AND-53), so the committee's
     * "Lokasi Peserta" live monitoring view reflects their latest position. 204 on success. Only
     * the student who owns the attempt may report, and only while it is IN_PROGRESS. Called once
     * on runner mount and every 5 minutes thereafter.
     */
    @POST("api/exam-attempts/{attemptId}/location")
    suspend fun reportExamLocation(
        @Path("attemptId") attemptId: String,
        @Body body: ExamAttemptLocationRequestDto,
    ): Response<Unit>

    /**
     * Records a device-integrity violation detected mid-attempt (AND-66): a remote-control
     * accessibility service appearing, an external display being attached, a screen recording
     * starting. Requires `take:exam` and attempt ownership, and only while the attempt is
     * IN_PROGRESS (400 once SUBMITTED/GRADED/LOCKED).
     *
     * Unlike `app-switch` this **never locks or scores the attempt** — these signals are heuristics
     * that can fire on a legitimate device, so the server builds a record the committee reads
     * instead of ending an exam on its own. `recorded` comes back false when the exam's
     * `enforceIntegrity` is off, meaning nothing was stored.
     */
    @POST("api/exam-attempts/{attemptId}/integrity-violation")
    suspend fun reportIntegrityViolation(
        @Path("attemptId") attemptId: String,
        @Body body: ExamIntegrityViolationRequestDto,
    ): Response<CbtObjectResponse<ExamIntegrityViolationResultDto>>
}
