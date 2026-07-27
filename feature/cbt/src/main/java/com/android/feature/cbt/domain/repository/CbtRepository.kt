package com.android.feature.cbt.domain.repository

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.model.ExamAttemptStart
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
}
