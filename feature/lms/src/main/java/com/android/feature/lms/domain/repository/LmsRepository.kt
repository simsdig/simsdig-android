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

    /** Call only when no submission exists yet: the server answers 409 once the work is turned in. */
    suspend fun createSubmissionDraft(assignmentId: String): Resource<Submission>

    /** "" clears the answer. */
    suspend fun saveSubmissionText(submissionId: String, textHtml: String): Resource<Submission>

    suspend fun addSubmissionFile(submissionId: String, file: UploadFile): Resource<LmsAttachment>

    suspend fun addSubmissionLink(submissionId: String, linkUrl: String): Resource<LmsAttachment>

    suspend fun removeSubmissionAttachment(attachmentId: String): Resource<Unit>

    suspend fun submitSubmission(submissionId: String): Resource<Submission>

    /** Server-gated: SUBMITTED only, and never past the deadline. */
    suspend fun unsubmitSubmission(submissionId: String): Resource<Submission>

    fun getCourseQuizzes(courseId: String): Flow<Resource<List<Quiz>>>

    fun getQuizDetail(quizId: String): Flow<Resource<Quiz>>

    fun getQuizAttempts(quizId: String): Flow<Resource<List<QuizAttemptSummary>>>

    /**
     * Resumes an IN_PROGRESS attempt before starting one, so reopening never spends an attempt. On a quiz bound to
     * one device either request names this phone, and nothing is sent when its id cannot be kept (SG-731).
     * A start of a quiz that requires a position waits for one, and is not sent without it (SG-733).
     * [reopenLast] opens the last attempt even once it is handed in, instead of starting the next one.
     * [resumeOnly] never starts one: with nothing to open it fails the way a deleted attempt does.
     * A start of a quiz that enforces integrity carries a Play Integrity token when one can be had, and is sent
     * without it otherwise (SG-735).
     */
    fun startOrResumeQuizAttempt(
        quizId: String,
        passcode: String? = null,
        reopenLast: Boolean = false,
        resumeOnly: Boolean = false,
    ): Flow<Resource<QuizAttemptDetail>>

    fun getQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>>

    /**
     * [flagged] is the full set of marked questions, not a delta. Succeeds with the ids the server refused to
     * store for ticking past the pick limit, empty when none. This call and the two below name
     * the phone whenever it has an id, since a teacher may bind the quiz to one device while it is being answered.
     * [singleDevice] is that switch as last read: on, a write that cannot name the phone is held back (SG-731).
     */
    suspend fun saveQuizAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
        singleDevice: Boolean,
    ): Resource<Set<String>>

    fun submitQuizAttempt(attemptId: String, singleDevice: Boolean): Flow<Resource<QuizAttemptDetail>>

    /** [reportId] is made once per leave and sent again on its retry, which Core then counts once (SG-307). */
    suspend fun reportQuizAppSwitch(attemptId: String, reportId: String): Resource<AppSwitchResult>

    /** The latest position while answering, for the teacher's Lokasi tab (SG-733). */
    suspend fun reportQuizLocation(attemptId: String, latitude: Double, longitude: Double): Resource<Unit>
}
