package com.android.feature.lms.domain.repository

import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.Submission
import com.android.feature.lms.domain.model.Topic
import com.android.feature.lms.domain.model.UploadFile
import kotlinx.coroutines.flow.Flow

interface LmsRepository {
    fun getCourses(): Flow<Resource<List<Course>>>

    fun getCourseDetail(courseId: String): Flow<Resource<CourseDetail>>

    fun getCourseMaterials(courseId: String): Flow<Resource<List<Material>>>

    fun getCourseTopics(courseId: String): Flow<Resource<List<Topic>>>

    fun reorderClasswork(courseId: String, items: List<ReorderClassworkEntry>): Flow<Resource<Unit>>

    fun getMaterialDetail(courseId: String, materialId: String): Flow<Resource<MaterialDetail>>

    fun markMaterialComplete(materialId: String): Flow<Resource<Unit>>

    fun getCourseAssignments(courseId: String): Flow<Resource<List<Assignment>>>

    fun getAssignmentDetail(assignmentId: String): Flow<Resource<AssignmentDetail>>

    // ---- Submission write flow ----
    //
    // A turn-in is not one call: the student edits a server-side DRAFT (text + up to 10 attachments,
    // each added and removed independently) and submits it separately, so every step below is its own
    // suspend call returning the fresh server state rather than one fire-and-forget orchestration.

    /**
     * Open the caller's DRAFT for an assignment, creating it if this is their first edit. Idempotent
     * server-side (an existing DRAFT is handed back), but it answers 409 once the work has been
     * turned in — call it only when no submission exists yet.
     */
    suspend fun createSubmissionDraft(assignmentId: String): Resource<Submission>

    /** Save the written answer. [textHtml] must be sanitized-HTML-safe; "" clears it. */
    suspend fun saveSubmissionText(submissionId: String, textHtml: String): Resource<Submission>

    /** Presign + upload [file], then attach it. Returns the created attachment (id included). */
    suspend fun addSubmissionFile(submissionId: String, file: UploadFile): Resource<LmsAttachment>

    suspend fun addSubmissionLink(submissionId: String, linkUrl: String): Resource<LmsAttachment>

    suspend fun removeSubmissionAttachment(attachmentId: String): Resource<Unit>

    suspend fun submitSubmission(submissionId: String): Resource<Submission>

    /** Withdraw a turn-in back to DRAFT. Server-gated: SUBMITTED only, and never past the deadline. */
    suspend fun unsubmitSubmission(submissionId: String): Resource<Submission>

    // ---- Quiz (kuis) ----

    fun getCourseQuizzes(courseId: String): Flow<Resource<List<Quiz>>>

    fun getQuizDetail(quizId: String): Flow<Resource<Quiz>>

    fun getQuizAttempts(quizId: String): Flow<Resource<List<QuizAttemptSummary>>>

    /**
     * Resumes the caller's IN_PROGRESS attempt when there is one, otherwise starts a fresh one.
     * Reading the quiz first is what keeps a student who merely reopens the screen from spending an
     * attempt (and from hitting the server's 409) — mirrors iOS's `QuizAttemptModel.begin`.
     * [passcode] goes only with a fresh start, for a quiz that `requiresPasscode`.
     */
    fun startOrResumeQuizAttempt(quizId: String, passcode: String? = null): Flow<Resource<QuizAttemptDetail>>

    fun getQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>>

    /** Dirty-only autosave; [flagged] is the full set of marked questions, not a delta. */
    suspend fun saveQuizAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
    ): Resource<Unit>

    fun submitQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>>

    /** Reports one leave of the app during a strict quiz (SG-245). */
    suspend fun reportQuizAppSwitch(attemptId: String): Resource<AppSwitchResult>
}
