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

    suspend fun getMyExams(forceRefresh: Boolean = false): Resource<List<Exam>>

    suspend fun getExamDetail(examId: String): Resource<ExamDetail>

    /** [integritySignals] empty means "client says clean", null means "not checked". The token is single-use: retry after `E-310049` needs a fresh one. */
    suspend fun startExamAttempt(
        examId: String,
        passcode: String?,
        deviceId: String,
        latitude: Double? = null,
        longitude: Double? = null,
        integrityToken: String? = null,
        integritySignals: List<String>? = null,
    ): Resource<ExamAttemptStart>

    suspend fun getExamAttempt(attemptId: String): Resource<ExamAttemptDetail>

    suspend fun saveExamAnswers(attemptId: String, answers: Map<String, AnswerResponse>): Resource<Unit>

    suspend fun submitExamAttempt(attemptId: String): Resource<ExamAttemptSubmitResult>

    /** [reportId] is made once per leave and sent again on its retry, which Core then counts once (SG-307). */
    suspend fun reportAppSwitch(attemptId: String, reportId: String): Resource<ExamAppSwitchResult>

    suspend fun uploadCameraFrame(attemptId: String, jpegBytes: ByteArray): Resource<Unit>

    suspend fun getMicrophoneState(attemptId: String): Resource<Boolean>

    suspend fun uploadAudioChunk(attemptId: String, webmBytes: ByteArray): Resource<Unit>

    suspend fun reportExamLocation(attemptId: String, latitude: Double, longitude: Double): Resource<Unit>

    suspend fun reportIntegrityViolation(
        attemptId: String,
        reason: String,
        detail: String? = null,
    ): Resource<ExamIntegrityViolationResult>
}
