package com.android.feature.cbt.domain.repository

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.model.ExamDetail

interface CbtRepository {

    /** Exams on the current student's roster (`GET /exams/me`), newest schedule window first. */
    suspend fun getMyExams(forceRefresh: Boolean = false): Resource<List<Exam>>

    /** Full exam content for the pre-start detail screen (`GET /exams/{examId}`). */
    suspend fun getExamDetail(examId: String): Resource<ExamDetail>

    /**
     * Starts a fresh attempt (pass the exam's passcode), or resumes an existing one on this device
     * (omit [passcode] — it's never re-checked once an attempt exists). See CbtErrors for the
     * distinct guard-failure messages.
     */
    suspend fun startExamAttempt(
        examId: String,
        passcode: String?,
        deviceId: String,
    ): Resource<ExamAttemptStart>

    /** The exam-taking runner's questions/answers (`GET /exam-attempts/{attemptId}`). */
    suspend fun getExamAttempt(attemptId: String): Resource<ExamAttemptDetail>

    /**
     * Autosaves [answers] keyed by exam question id (`PATCH /exam-attempts/{attemptId}`, AND-50).
     * Upserted per question — pass only what changed since the last save; omitted questions are left
     * untouched server-side. Documented as safe to resend on a transient failure.
     */
    suspend fun saveExamAnswers(attemptId: String, answers: Map<String, ExamAnswerResponse>): Resource<Unit>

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
}
