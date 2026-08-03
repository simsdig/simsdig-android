package com.android.feature.cbt.domain.repository

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamIntegrityViolationResult

interface CbtRepository {

    /** Exams on the current student's roster (`GET /exams/me`), newest schedule window first. */
    suspend fun getMyExams(forceRefresh: Boolean = false): Resource<List<Exam>>

    /** Full exam content for the pre-start detail screen (`GET /exams/{examId}`). */
    suspend fun getExamDetail(examId: String): Resource<ExamDetail>

    /**
     * Starts a fresh attempt (pass the exam's passcode), or resumes an existing one on this device
     * (omit [passcode] — it's never re-checked once an attempt exists). See CbtErrors for the
     * distinct guard-failure messages. [latitude]/[longitude] (AND-53) must be supplied when the
     * exam's `requireLocation` is true — the caller is expected to have already obtained a fix
     * and blocked the call otherwise, per that flag's documented "join is blocked" contract.
     *
     * [integrityToken] and [integritySignals] (AND-66) are the device-integrity evidence CR-539
     * verifies. Both are optional to the server: a missing token records the start as unverified
     * rather than refusing it, and an **empty** [integritySignals] is a meaningful positive claim
     * ("client says clean") that null is not ("did not check"). The token is single-use, so a retry
     * after a `CR-310049` rejection must carry a fresh one.
     */
    suspend fun startExamAttempt(
        examId: String,
        passcode: String?,
        deviceId: String,
        latitude: Double? = null,
        longitude: Double? = null,
        integrityToken: String? = null,
        integritySignals: List<String>? = null,
    ): Resource<ExamAttemptStart>

    /** The exam-taking runner's questions/answers (`GET /exam-attempts/{attemptId}`). */
    suspend fun getExamAttempt(attemptId: String): Resource<ExamAttemptDetail>

    /**
     * Autosaves [answers] keyed by exam question id (`PATCH /exam-attempts/{attemptId}`, AND-50).
     * Upserted per question — pass only what changed since the last save; omitted questions are left
     * untouched server-side. Documented as safe to resend on a transient failure.
     */
    suspend fun saveExamAnswers(attemptId: String, answers: Map<String, AnswerResponse>): Resource<Unit>

    /**
     * Finalizes an IN_PROGRESS attempt (`POST /exam-attempts/{attemptId}/submit`, AND-50); scores
     * every question, unanswered ones included. Fails with 400 if already SUBMITTED/GRADED.
     */
    suspend fun submitExamAttempt(attemptId: String): Resource<ExamAttemptSubmitResult>

    /**
     * Reports that the student left the exam app while attempting it
     * (`POST /exam-attempts/{attemptId}/app-switch`, AND-51). Unlike autosave, not safe to retry:
     * each call increments the server's counter, so resending a timed-out request would over-report
     * a single real switch.
     */
    suspend fun reportAppSwitch(attemptId: String): Resource<ExamAppSwitchResult>

    /**
     * Uploads one 720p 16:9 JPEG webcam proctoring frame (`POST /exam-attempts/{attemptId}/camera`,
     * AND-52). Raw bytes, max 4MB. 403 when the exam's `cameraMode` is OFF — the caller treats
     * that as "capture disabled", not a surfaced error.
     */
    suspend fun uploadCameraFrame(attemptId: String, jpegBytes: ByteArray): Resource<Unit>

    /**
     * Whether the committee currently has this attempt's microphone unmuted
     * (`GET /exam-attempts/{attemptId}/mic`, AND-52). Polled by the runner while IN_PROGRESS.
     */
    suspend fun getMicrophoneState(attemptId: String): Resource<Boolean>

    /**
     * Uploads one short microphone chunk while unmuted (`POST /exam-attempts/{attemptId}/audio`,
     * AND-52). Raw `audio/webm` opus bytes. 403 when the committee isn't currently listening — the
     * caller treats that as "capture disabled", not a surfaced error.
     */
    suspend fun uploadAudioChunk(attemptId: String, webmBytes: ByteArray): Resource<Unit>

    /**
     * Re-reports the student's live position while sitting the exam (`POST
     * /exam-attempts/{attemptId}/location`, AND-53), fired once on runner mount and every 5
     * minutes while IN_PROGRESS so the committee's monitoring view reflects the latest position.
     */
    suspend fun reportExamLocation(attemptId: String, latitude: Double, longitude: Double): Resource<Unit>

    /**
     * Records a device-integrity violation detected mid-attempt
     * (`POST /exam-attempts/{attemptId}/integrity-violation`, AND-66). Not safe to retry, for the
     * same reason as [reportAppSwitch]: each call appends an evidence row, so resending a timed-out
     * request would double-count one real violation. Never changes the attempt's status — the
     * committee reads the record and decides.
     */
    suspend fun reportIntegrityViolation(
        attemptId: String,
        reason: String,
        detail: String? = null,
    ): Resource<ExamIntegrityViolationResult>
}
