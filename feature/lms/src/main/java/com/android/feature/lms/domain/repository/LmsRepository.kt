package com.android.feature.lms.domain.repository

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.ReorderClassworkEntry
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

    /**
     * Orchestrates the full turn-in: presigned upload of [file] to S3, (create submission if
     * needed), attach the uploaded file, then submit. Emits Loading then Success/Error.
     */
    fun submitAssignment(
        assignmentId: String,
        submissionId: String?,
        file: UploadFile,
    ): Flow<Resource<Unit>>

    // ---- Quiz (kuis) ----

    fun getCourseQuizzes(courseId: String): Flow<Resource<List<Quiz>>>

    fun getQuizDetail(quizId: String): Flow<Resource<Quiz>>

    fun getQuizAttempts(quizId: String): Flow<Resource<List<QuizAttemptSummary>>>

    /**
     * Resumes the caller's IN_PROGRESS attempt when there is one, otherwise starts a fresh one.
     * Reading the quiz first is what keeps a student who merely reopens the screen from spending an
     * attempt (and from hitting the server's 409) — mirrors iOS's `QuizAttemptModel.begin`.
     */
    fun startOrResumeQuizAttempt(quizId: String): Flow<Resource<QuizAttemptDetail>>

    fun getQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>>

    /** Dirty-only autosave; [flagged] is the full set of marked questions, not a delta. */
    suspend fun saveQuizAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
    ): Resource<Unit>

    fun submitQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>>
}
