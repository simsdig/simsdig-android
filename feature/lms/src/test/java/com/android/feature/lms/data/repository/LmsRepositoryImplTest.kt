package com.android.feature.lms.data.repository

import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.core.assessment.data.dto.AppSwitchResultDto
import com.android.core.question.data.dto.AttemptAutosaveResultDto
import com.android.core.common.Resource
import com.android.feature.lms.data.repository.LmsErrors
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.assignmentDetailDto
import com.android.feature.lms.assignmentDto
import com.android.feature.lms.courseGroupDto
import com.android.feature.lms.assignmentSubmissionDto
import com.android.feature.lms.attachmentDto
import com.android.feature.lms.courseDto
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.AssignmentRosterEntryDto
import com.android.feature.lms.data.remote.dto.CourseOwnerDto
import com.android.feature.lms.data.remote.dto.LmsListResponse
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.PresignedResponseDto
import com.android.feature.lms.data.remote.dto.PresignedResultDto
import com.android.feature.lms.data.remote.dto.QuizAutosaveRequestDto
import com.android.feature.lms.data.remote.dto.QuizLastAttemptDto
import com.android.feature.lms.data.remote.dto.QuizStartRequestDto
import com.android.feature.lms.data.remote.dto.ReorderClassworkRequestDto
import com.android.feature.lms.data.remote.dto.TopicDto
import com.android.feature.lms.domain.model.ClassworkKind
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.errorEnvelope
import com.android.feature.lms.errorResponse
import com.android.feature.lms.groupSetDto
import com.android.feature.lms.materialDto
import com.android.feature.lms.quizAttemptDetailDto
import com.android.feature.lms.quizAttemptDto
import com.android.feature.lms.quizDto
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.submissionSummaryDto
import com.android.feature.lms.uploadFile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import okhttp3.Response as OkHttpResponse

/**
 * The student LMS data layer: which endpoint a read actually hits, what a null `result` means on
 * each of the two envelope conventions, and which sentence a failure reaches the reader as.
 *
 * The two flows worth the most here are the ones a naive stub would let pass while broken. Resuming
 * a quiz is a read-then-decide — `POST /attempts` answers 409 once an attempt is open, so a test
 * that only stubs `startQuizAttempt` proves nothing about resume. And a tugas merges a *best-effort*
 * second read: when it fails the screen must still render from the summary rather than erroring out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LmsRepositoryImplTest {

    private val api = mockk<LmsApiService>()
    private val uploadClient = mockk<OkHttpClient>()
    private val repository = LmsRepositoryImpl(api, uploadClient, currentUserId = { ME })

    @Before
    fun setUp() = silenceAndroidLog()

    // ---- the two envelope conventions ----

    /**
     * `result: null` is not one thing. A list read treats it as "nothing yet" and hands back an
     * empty list; an object read has nothing to render and must say so. The same body is fed to
     * both so the difference cannot be blamed on the fixture.
     */
    @Test
    fun `a null result is an empty list for a list read`() = runTest {
        coEvery { api.getCourses(any(), any()) } returns Response.success(LmsListResponse(result = null))

        assertEquals(emptyList<Any>(), repository.getCourses().success())
    }

    @Test
    fun `a null result is a parse error for an object read`() = runTest {
        coEvery { api.getCourseDetail("course-1") } returns Response.success(LmsObjectResponse(result = null))

        assertEquals("Gagal memproses data", repository.getCourseDetail("course-1").error().message)
    }

    @Test
    fun `a course list read emits the spinner before the rows`() = runTest {
        coEvery { api.getCourses(any(), any()) } returns
            Response.success(LmsListResponse(result = listOf(courseDto())))

        val emissions = repository.getCourses().emissions()

        assertTrue("a reader must see the spinner first", emissions.first() is Resource.Loading)
        assertEquals(listOf("course-1"), (emissions.last() as Resource.Success).data!!.map { it.id })
    }

    // ---- material detail is picked out of the list, not fetched ----

    /**
     * The backend exposes no single-material GET, so the detail is the matching row of the whole
     * materials list. A materialId that is not in the list therefore cannot be a 404 — it is a
     * successful read the mapper found nothing in.
     */
    @Test
    fun `material detail is picked out of the course materials list by id`() = runTest {
        coEvery { api.getCourseMaterials("course-1") } returns Response.success(
            LmsListResponse(result = listOf(materialDto(id = "material-1"), materialDto(id = "material-2", title = "Integral"))),
        )

        val detail = repository.getMaterialDetail("course-1", "material-2").success()

        assertEquals("material-2", detail.id)
        assertEquals("Integral", detail.title)
        coVerify(exactly = 1) { api.getCourseMaterials("course-1") }
    }

    @Test
    fun `a material absent from the list reads as a parse failure, not a 404`() = runTest {
        coEvery { api.getCourseMaterials("course-1") } returns
            Response.success(LmsListResponse(result = listOf(materialDto(id = "material-1"))))

        assertEquals(
            "Gagal memproses data",
            repository.getMaterialDetail("course-1", "material-9").error().message,
        )
    }

    // ---- the tugas and its best-effort second read ----

    @Test
    fun `an assignment with a submission merges the full row over the summary`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = submissionSummaryDto(id = "submission-1"))),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns Response.success(
            LmsListResponse(
                result = listOf(
                    AssignmentRosterEntryDto(
                        submission = assignmentSubmissionDto(id = "submission-1", feedback = "Bagus"),
                    ),
                ),
            ),
        )

        val submission = repository.getAssignmentDetail("assignment-1").success().submission!!

        assertEquals("Bagus", submission.feedback)
        assertEquals(listOf("attachment-1"), submission.attachments.map { it.id })
    }

    /**
     * The roster read is the only source of the student's own attachments and feedback, but it is
     * not allowed to sink the screen: a non-2xx must still leave the summary on display.
     */
    @Test
    fun `a failing submissions read still delivers the assignment with its summary submission`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(
                result = assignmentDetailDto(
                    mySubmission = submissionSummaryDto(id = "submission-1", status = "SUBMITTED"),
                ),
            ),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns errorResponse(500, "")

        val detail = repository.getAssignmentDetail("assignment-1").success()

        assertEquals("submission-1", detail.submission?.id)
        assertEquals(SubmissionStatus.SUBMITTED, detail.submission?.status)
        assertNull("the summary shape carries no answer text", detail.submission?.textContent)
    }

    @Test
    fun `a submissions read that throws is swallowed the same way`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = submissionSummaryDto())),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } throws IOException("socket closed")

        assertEquals("submission-1", repository.getAssignmentDetail("assignment-1").success().submission?.id)
    }

    /** A student's roster holds exactly one row, so an id that does not line up still resolves. */
    @Test
    fun `the only roster row is taken even when its id does not match the summary`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = submissionSummaryDto(id = "summary-id"))),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns Response.success(
            LmsListResponse(
                result = listOf(AssignmentRosterEntryDto(submission = assignmentSubmissionDto(id = "real-id"))),
            ),
        )

        assertEquals("real-id", repository.getAssignmentDetail("assignment-1").success().submission?.id)
    }

    /** No submission means nothing to merge — the second round trip is never spent. */
    @Test
    fun `an assignment nobody has started reads exactly one endpoint`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns
            Response.success(LmsObjectResponse(result = assignmentDetailDto(mySubmission = null)))

        assertNull(repository.getAssignmentDetail("assignment-1").success().submission)
        coVerify(exactly = 0) { api.getAssignmentSubmissions(any()) }
    }

    @Test
    fun `an individual assignment carries no group`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = submissionSummaryDto())),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns Response.success(
            LmsListResponse(result = listOf(AssignmentRosterEntryDto(submission = assignmentSubmissionDto()))),
        )

        val detail = repository.getAssignmentDetail("assignment-1").success()

        assertEquals(false, detail.isGroupAssignment)
        assertNull(detail.ownGroup)
        assertEquals(false, detail.isWorkingAlone)
    }

    /** Only the roster row names the group, so it is read even though nothing is there to merge. */
    @Test
    fun `a group assignment nobody has started still reads the caller's group`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = null, groupSet = groupSetDto())),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns Response.success(
            LmsListResponse(result = listOf(AssignmentRosterEntryDto(group = courseGroupDto(), submission = null))),
        )

        val detail = repository.getAssignmentDetail("assignment-1").success()

        assertNull(detail.submission)
        assertEquals("Kelompok Proyek", detail.groupSetName)
        assertEquals("Kelompok 1", detail.ownGroup?.name)
        assertEquals(listOf("Ani", "Budi"), detail.ownGroup?.members?.map { it.name })
        assertEquals(false, detail.isWorkingAlone)
    }

    @Test
    fun `a group assignment loads the shared submission with who handed it in`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(
                result = assignmentDetailDto(
                    mySubmission = submissionSummaryDto(status = "GRADED", score = 85.0),
                    groupSet = groupSetDto(),
                ),
            ),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns Response.success(
            LmsListResponse(
                result = listOf(
                    AssignmentRosterEntryDto(
                        group = courseGroupDto(),
                        submission = assignmentSubmissionDto(
                            status = "GRADED",
                            score = 85.0,
                            feedback = "Kerja sama yang bagus",
                            group = courseGroupDto(),
                            submittedBy = CourseOwnerDto(id = "student-a", name = "Ani"),
                        ),
                    ),
                ),
            ),
        )

        val submission = repository.getAssignmentDetail("assignment-1").success().submission!!

        assertEquals(85.0, submission.grade)
        assertEquals("Kerja sama yang bagus", submission.feedback)
        assertEquals("Ani", submission.submittedByName)
        assertEquals("group-1", submission.group?.id)
        assertEquals(listOf("attachment-1"), submission.attachments.map { it.id })
    }

    @Test
    fun `a failed roster read on a group assignment does not read as working alone`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = null, groupSet = groupSetDto())),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns errorResponse(500, "")

        val detail = repository.getAssignmentDetail("assignment-1").success()

        assertEquals(true, detail.isGroupAssignment)
        assertNull(detail.ownGroup)
        assertEquals(false, detail.isWorkingAlone)
    }

    @Test
    fun `a member in no group of the set works alone`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(
            LmsObjectResponse(result = assignmentDetailDto(mySubmission = submissionSummaryDto(), groupSet = groupSetDto())),
        )
        coEvery { api.getAssignmentSubmissions("assignment-1") } returns Response.success(
            LmsListResponse(result = listOf(AssignmentRosterEntryDto(group = null, submission = assignmentSubmissionDto()))),
        )

        val detail = repository.getAssignmentDetail("assignment-1").success()

        assertEquals(true, detail.isGroupAssignment)
        assertNull(detail.ownGroup)
        assertEquals(true, detail.isWorkingAlone)
        assertEquals("submission-1", detail.submission?.id)
    }

    // ---- resume vs start ----

    /**
     * The whole point of reading the quiz first: an attempt already IN_PROGRESS is re-read, never
     * re-created. `POST /attempts` answers 409 in that state, so a blind POST would turn reopening
     * the screen into an error.
     */
    @Test
    fun `an open attempt is resumed through the attempt endpoint, never started again`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS")),
            ),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        assertEquals("attempt-9", repository.startOrResumeQuizAttempt("quiz-1").success().id)

        coVerify(exactly = 1) { api.getQuizAttempt("attempt-9") }
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `a quiz closed to the browser is started and resumed as any other`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(allowBrowser = false)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

        repository.startOrResumeQuizAttempt("quiz-1").success()

        coVerify(exactly = 1) { api.startQuizAttempt("quiz-1", match { it.surface == "MOBILE" }) }

        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(
                    myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS"),
                    allowBrowser = false,
                ),
            ),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        assertEquals("attempt-9", repository.startOrResumeQuizAttempt("quiz-1").success().id)

        coVerify(exactly = 1) { api.getQuizAttempt("attempt-9") }
        coVerify(exactly = 1) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `a quiz with no attempt yet starts a fresh one`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

        assertEquals("attempt-1", repository.startOrResumeQuizAttempt("quiz-1").success().id)

        coVerify(exactly = 1) { api.startQuizAttempt("quiz-1", any()) }
        coVerify(exactly = 0) { api.getQuizAttempt(any()) }
    }

    @Test
    fun `a finished last attempt starts a new one rather than reopening it`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-1", status = "GRADED")),
            ),
        )
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-2")))

        assertEquals("attempt-2", repository.startOrResumeQuizAttempt("quiz-1").success().id)
        coVerify(exactly = 0) { api.getQuizAttempt(any()) }
    }

    /**
     * A status this build does not know is kept as UNKNOWN rather than erasing `myLastAttempt`
     * (SG-253). Only IN_PROGRESS resumes, so the start goes ahead and the server, which does know the
     * status, decides — the same call it made before, now without losing the row on the way.
     */
    @Test
    fun `an unrecognised last-attempt status is not resumed and falls through to a start`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "ABANDONED")),
            ),
        )
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

        repository.startOrResumeQuizAttempt("quiz-1").success()

        coVerify(exactly = 0) { api.getQuizAttempt(any()) }
        coVerify(exactly = 1) { api.startQuizAttempt("quiz-1", any()) }
    }

    @Test
    fun `a quiz that cannot be read is not started at all`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns errorResponse(404, "")

        assertEquals(LmsErrors.QUIZ_UNAVAILABLE, repository.startOrResumeQuizAttempt("quiz-1").error().message)
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
        coVerify(exactly = 0) { api.getQuizAttempt(any()) }
    }

    // ---- scheduled classwork is a 404 for a student (SG-353) ----

    private fun <T> Resource.Error<T>.assertUnavailable(message: String, code: String) {
        assertEquals(message, this.message)
        assertEquals(code, this.code)
    }

    @Test
    fun `a 404 on an assignment detail is unavailable whether or not it carries an envelope`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns
            errorResponse(404, errorEnvelope(code = "E-160001", message = "Tugas tidak ditemukan"))
        repository.getAssignmentDetail("assignment-1").error()
            .assertUnavailable(LmsErrors.ASSIGNMENT_UNAVAILABLE, "E-160001")

        coEvery { api.getAssignmentDetail("assignment-1") } returns errorResponse(404, "")
        repository.getAssignmentDetail("assignment-1").error()
            .assertUnavailable(LmsErrors.ASSIGNMENT_UNAVAILABLE, "E-160001")
    }

    @Test
    fun `a 500 on an assignment detail keeps its own message and no unavailable code`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns errorResponse(500, "")

        val error = repository.getAssignmentDetail("assignment-1").error()

        assertEquals("Terjadi kesalahan server", error.message)
        assertFalse(LmsErrors.isUnavailable(error.code))
    }

    @Test
    fun `a 404 on a quiz detail or its attempts is unavailable`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            errorResponse(404, errorEnvelope(code = "E-370004", message = "Kuis tidak ditemukan"))
        coEvery { api.getQuizAttempts("quiz-1") } returns errorResponse(404, "")

        repository.getQuizDetail("quiz-1").error().assertUnavailable(LmsErrors.QUIZ_UNAVAILABLE, "E-370004")
        repository.getQuizAttempts("quiz-1").error().assertUnavailable(LmsErrors.QUIZ_UNAVAILABLE, "E-370004")
    }

    @Test
    fun `a 404 on the start call is unavailable`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            errorResponse(404, errorEnvelope(code = "E-370004", message = "Kuis tidak ditemukan"))

        repository.startOrResumeQuizAttempt("quiz-1").error()
            .assertUnavailable(LmsErrors.QUIZ_UNAVAILABLE, "E-370004")
    }

    @Test
    fun `a 404 on the initial quiz read of a start is unavailable`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            errorResponse(404, errorEnvelope(code = "E-370004", message = "Kuis tidak ditemukan"))

        repository.startOrResumeQuizAttempt("quiz-1").error()
            .assertUnavailable(LmsErrors.QUIZ_UNAVAILABLE, "E-370004")
    }

    @Test
    fun `an old server's not-yet-open start keeps its own message and is not unavailable`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            errorResponse(400, errorEnvelope(code = "E-370010", message = "Kuis belum dibuka"))

        val error = repository.startOrResumeQuizAttempt("quiz-1").error()

        assertEquals("Kuis belum dibuka (quiz/start E-370010 400)", error.message)
        assertFalse(LmsErrors.isUnavailable(error.code))
    }

    @Test
    fun `a resume whose attempt is gone says so, not that the quiz is unavailable`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS")),
            ),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            errorResponse(404, errorEnvelope(code = "E-370005", message = "Pengerjaan tidak ditemukan"))

        val error = repository.startOrResumeQuizAttempt("quiz-1").error()

        assertEquals("${LmsErrors.QUIZ_ATTEMPT_GONE} (E-370005)", error.message)
        assertTrue(LmsErrors.isAttemptGone(error.code))
        assertFalse(LmsErrors.isUnavailable(error.code))
    }

    // ---- a screen that may only resume (SG-769) ----

    @Test
    fun `asked to resume only, an open attempt is opened as ever`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS")),
            ),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        assertEquals("attempt-9", repository.startOrResumeQuizAttempt("quiz-1", resumeOnly = true).success().id)
    }

    @Test
    fun `asked to resume only, a quiz with nothing open starts nothing`() = runTest {
        for (last in listOf(null, QuizLastAttemptDto(id = "attempt-9", status = "SUBMITTED"))) {
            coEvery { api.getQuizDetail("quiz-1") } returns
                Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = last)))

            val error = repository.startOrResumeQuizAttempt("quiz-1", resumeOnly = true).error()

            assertEquals(LmsErrors.NO_OPEN_ATTEMPT, error.message)
            assertTrue(LmsErrors.isAttemptGone(error.code))
        }
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
        coVerify(exactly = 0) { api.getQuizAttempt(any(), any()) }
    }

    @Test
    fun `an attempt read by its id tells a deleted attempt from an unavailable quiz`() = runTest {
        coEvery { api.getQuizAttempt("attempt-9") } returns
            errorResponse(404, errorEnvelope(code = "E-370005", message = "Pengerjaan tidak ditemukan"))
        val gone = repository.getQuizAttempt("attempt-9").error()
        assertEquals("${LmsErrors.QUIZ_ATTEMPT_GONE} (E-370005)", gone.message)
        assertTrue(LmsErrors.isAttemptGone(gone.code))

        coEvery { api.getQuizAttempt("attempt-9") } returns
            errorResponse(404, errorEnvelope(code = "E-370004", message = "Kuis tidak ditemukan"))
        repository.getQuizAttempt("attempt-9").error().assertUnavailable(LmsErrors.QUIZ_UNAVAILABLE, "E-370004")
    }

    @Test
    fun `a save and a submit say when the attempt is over`() = runTest {
        val refusals = listOf(
            Triple(400, "E-370014", LmsErrors.QUIZ_ATTEMPT_ALREADY_SUBMITTED),
            Triple(404, "E-370005", LmsErrors.QUIZ_ATTEMPT_GONE),
        )
        for ((status, code, sentence) in refusals) {
            coEvery { api.saveQuizAnswers("attempt-9", any()) } returns errorResponse(status, errorEnvelope(code = code))
            coEvery { api.submitQuizAttempt("attempt-9") } returns errorResponse(status, errorEnvelope(code = code))

            val save = repository.saveQuizAnswers(
                "attempt-9",
                mapOf("question-1" to AnswerResponse.Essay("x")),
                flagged = emptySet(),
                singleDevice = false,
            ) as Resource.Error
            val submit = repository.submitQuizAttempt("attempt-9", singleDevice = false).error()

            for (error in listOf(save, submit)) {
                assertEquals("$sentence ($code)", error.message)
                assertTrue(LmsErrors.isAttemptOver(error.code))
            }
        }
    }

    @Test
    fun `a resume the server answers with QUIZ_NOT_FOUND is unavailable`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS")),
            ),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            errorResponse(404, errorEnvelope(code = "E-370004", message = "Kuis tidak ditemukan"))

        repository.startOrResumeQuizAttempt("quiz-1").error()
            .assertUnavailable(LmsErrors.QUIZ_UNAVAILABLE, "E-370004")
    }

    @Test
    fun `a 404 with another code keeps the server's message`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            errorResponse(404, errorEnvelope(code = "E-370099", message = "Kelompok tidak ditemukan"))

        val error = repository.getQuizDetail("quiz-1").error()

        assertFalse(LmsErrors.isUnavailable(error.code))
        assertTrue(error.message.orEmpty().startsWith("Kelompok tidak ditemukan"))
    }

    // ---- group quizzes (SG-264) ----

    /**
     * `myLastAttempt` on a group quiz can be a teammate's live attempt, which the server opens to its
     * starter only. Reading it would answer a bare 403 and starting would answer the 409, so the
     * student is told who is working instead.
     */
    @Test
    fun `a teammate's live group attempt is neither opened nor started over`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(result = groupQuizDto(liveAttemptStartedBy = CourseOwnerDto(id = "student-a", name = "Ani"))),
        )

        val message = repository.startOrResumeQuizAttempt("quiz-1").error().message.orEmpty()

        assertTrue(message, message.startsWith("Kuis ini sedang dikerjakan oleh Ani."))
        coVerify(exactly = 0) { api.getQuizAttempt(any()) }
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `the starter's own live group attempt is resumed`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(result = groupQuizDto(liveAttemptStartedBy = CourseOwnerDto(id = ME, name = "Budi"))),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        assertEquals("attempt-9", repository.startOrResumeQuizAttempt("quiz-1").success().id)
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    /** Before the session knows who is signed in, the attempt is taken as the student's: the server decides. */
    @Test
    fun `a live group attempt is resumed when the signed-in user is not known`() = runTest {
        val repository = LmsRepositoryImpl(api, uploadClient, currentUserId = { null })
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(result = groupQuizDto(liveAttemptStartedBy = CourseOwnerDto(id = "student-a", name = "Ani"))),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        assertEquals("attempt-9", repository.startOrResumeQuizAttempt("quiz-1").success().id)
    }

    @Test
    fun `a group quiz whose last attempt is handed in starts the group's next one`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(
                    groupSet = groupSetDto(),
                    myLastAttempt = QuizLastAttemptDto(
                        id = "attempt-1",
                        status = "GRADED",
                        startedBy = CourseOwnerDto(id = "student-a", name = "Ani"),
                    ),
                ),
            ),
        )
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-2")))

        assertEquals("attempt-2", repository.startOrResumeQuizAttempt("quiz-1").success().id)
        coVerify(exactly = 0) { api.getQuizAttempt(any()) }
    }

    /** A teammate who started after this screen loaded: the server's sentence names them. */
    @Test
    fun `a group start refused because a teammate is working shows the server's sentence`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(groupSet = groupSetDto())))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            errorResponse(409, errorEnvelope(code = "E-370032", message = "Kuis sedang dikerjakan oleh Ani"))

        assertEquals(
            "Kuis sedang dikerjakan oleh Ani (quiz/start E-370032 409)",
            repository.startOrResumeQuizAttempt("quiz-1").error().message,
        )
    }

    /** Whose attempt it is comes with the quiz: no extra round trip on the way to a start. */
    @Test
    fun `a start never reads the attempt list`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(groupSet = groupSetDto(), myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

        repository.startOrResumeQuizAttempt("quiz-1").success()

        coVerify(exactly = 0) { api.getQuizAttempts(any()) }
    }

    private fun groupQuizDto(liveAttemptStartedBy: CourseOwnerDto) = quizDto(
        groupSet = groupSetDto(),
        myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS", startedBy = liveAttemptStartedBy),
    )

    // ---- attempts list, autosave, submit ----

    /**
     * Oldest first, so "Percobaan #1" reads top-down like the paper attempt log it replaces. Only a
     * row with no id is dropped: one with a status this build does not know still counts toward the
     * attempt limit server-side, so it stays (SG-253).
     */
    @Test
    fun `the attempt history is ordered oldest first and drops only rows with no id`() = runTest {
        coEvery { api.getQuizAttempts("quiz-1") } returns Response.success(
            LmsListResponse(
                result = listOf(
                    quizAttemptDto(id = "attempt-3", attemptNumber = 3),
                    quizAttemptDto(id = "attempt-x", status = "ABANDONED", attemptNumber = 2),
                    quizAttemptDto(id = "attempt-1", attemptNumber = 1),
                    quizAttemptDto(id = null, attemptNumber = 4),
                ),
            ),
        )

        val attempts = repository.getQuizAttempts("quiz-1").success()

        assertEquals(listOf("attempt-1", "attempt-x", "attempt-3"), attempts.map { it.id })
        assertEquals(QuizAttemptStatus.UNKNOWN, attempts[1].status)
    }

    @Test
    fun `a locked attempt stays in the history`() = runTest {
        coEvery { api.getQuizAttempts("quiz-1") } returns Response.success(
            LmsListResponse(result = listOf(quizAttemptDto(status = "LOCKED", totalScore = null))),
        )

        val attempts = repository.getQuizAttempts("quiz-1").success()

        assertEquals(listOf(QuizAttemptStatus.LOCKED), attempts.map { it.status })
    }

    // ---- strict quizzes (SG-253) ----

    /** A strict quiz refuses a start that names no surface; a loose one ignores the body. */
    @Test
    fun `a fresh start names the mobile surface and carries the code it was given`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        val body = slot<QuizStartRequestDto>()
        coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

        repository.startOrResumeQuizAttempt("quiz-1", passcode = "ABCDEF").success()

        assertEquals(QuizStartRequestDto(surface = "MOBILE", passcode = "ABCDEF"), body.captured)
    }

    @Test
    fun `a start without a code still names the surface`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        val body = slot<QuizStartRequestDto>()
        coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

        repository.startOrResumeQuizAttempt("quiz-1").success()

        assertEquals(QuizStartRequestDto(surface = "MOBILE", passcode = null), body.captured)
    }

    /** A code rotated mid-attempt must never lock the student out of the attempt they already hold. */
    @Test
    fun `a resume never posts a start, code or not`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(myLastAttempt = QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS")),
            ),
        )
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        repository.startOrResumeQuizAttempt("quiz-1", passcode = "ABCDEF").success()

        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `a wrong code is refused with the server's own sentence`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            errorResponse(400, errorEnvelope(code = "E-370025", field = "passcode", message = "Kode akses salah"))

        assertEquals(
            "Kode akses salah (quiz/start E-370025 400)",
            repository.startOrResumeQuizAttempt("quiz-1", passcode = "WRONG").error().message,
        )
    }

    @Test
    fun `an app switch report sends its reportId and maps the count, the warnings left and the lock`() = runTest {
        coEvery { api.reportQuizAppSwitch("attempt-1", AppSwitchReportBody("report-1")) } returns Response.success(
            LmsObjectResponse(result = AppSwitchResultDto(appSwitchCount = 3, remainingWarnings = 0, locked = true)),
        )

        val result = repository.reportQuizAppSwitch("attempt-1", "report-1") as Resource.Success

        assertEquals(3, result.data?.appSwitchCount)
        assertEquals(0, result.data?.remainingWarnings)
        assertEquals(true, result.data?.locked)
    }

    @Test
    fun `an app switch report on a closed attempt quotes the refusal`() = runTest {
        coEvery { api.reportQuizAppSwitch("attempt-1", any()) } returns
            errorResponse(400, errorEnvelope(code = "E-370014", message = "Percobaan sudah dikumpulkan"))

        val result = repository.reportQuizAppSwitch("attempt-1", "report-1") as Resource.Error

        assertEquals("Percobaan sudah dikumpulkan (quiz/app-switch E-370014 400)", result.message)
        assertTrue("Core's refusal lets a back-out go (SG-273)", result.isRefused)
    }

    /** A proxy's page or a 5xx is a failure to answer, which keeps a strict back-out on the attempt. */
    @Test
    fun `an app switch report the server fails to answer is not a refusal`() = runTest {
        coEvery { api.reportQuizAppSwitch("attempt-1", any()) } returns
            errorResponse(403, "<html>Blocked</html>")
        assertFalse((repository.reportQuizAppSwitch("attempt-1", "report-1") as Resource.Error).isRefused)

        coEvery { api.reportQuizAppSwitch("attempt-1", any()) } returns
            errorResponse(503, errorEnvelope(code = "E-000001", message = "Server error"))
        assertFalse((repository.reportQuizAppSwitch("attempt-1", "report-1") as Resource.Error).isRefused)
    }

    @Test
    fun `an app switch report with no count is a parse failure, and offline is not blamed on it`() = runTest {
        coEvery { api.reportQuizAppSwitch("attempt-1", any()) } returns
            Response.success(LmsObjectResponse(result = AppSwitchResultDto(appSwitchCount = null)))
        assertEquals(
            "Gagal memproses data",
            (repository.reportQuizAppSwitch("attempt-1", "report-1") as Resource.Error).message,
        )

        coEvery { api.reportQuizAppSwitch("attempt-1", any()) } throws IOException("unreachable")
        val offline = repository.reportQuizAppSwitch("attempt-1", "report-1") as Resource.Error
        assertEquals("Masalah koneksi internet", offline.message)
        assertTrue("a dropped connection is told from Core's failure (SG-273)", offline.isOffline)
    }

    /** Cancellation is the caller's scope going away, not a failed report to show. */
    @Test
    fun `a cancelled app switch report is rethrown, not turned into an error`() = runTest {
        coEvery { api.reportQuizAppSwitch("attempt-1", any()) } throws CancellationException("screen popped")

        val thrown = try {
            repository.reportQuizAppSwitch("attempt-1", "report-1")
            null
        } catch (e: CancellationException) {
            e
        }

        assertEquals("screen popped", thrown?.message)
    }

    /** Nothing dirty means nothing to send — the autosave must not spend a round trip on it. */
    @Test
    fun `an empty autosave payload succeeds without touching the API`() = runTest {
        val result = repository.saveQuizAnswers("attempt-1", emptyMap(), setOf("question-1"), singleDevice = false)

        assertTrue(result is Resource.Success)
        coVerify(exactly = 0) { api.saveQuizAnswers(any(), any()) }
    }

    @Test
    fun `a submitted attempt comes back as the graded detail`() = runTest {
        coEvery { api.submitQuizAttempt("attempt-1") } returns Response.success(
            LmsObjectResponse(result = quizAttemptDetailDto(status = "GRADED")),
        )

        assertEquals("attempt-1", repository.submitQuizAttempt("attempt-1", singleDevice = false).success().id)
    }

    // ---- the three-step file upload ----

    @Test
    fun `an uploaded file is presigned, PUT to storage, then attached with the staged preview url`() = runTest {
        presignedAnswers(uploadUrl = "https://storage.test/put?sig=abc", previewUrl = "/api/files/staged/abc-123")
        storageAnswers(code = 200)
        val body = slot<AddAttachmentRequestDto>()
        coEvery { api.addSubmissionAttachment("submission-1", capture(body)) } returns
            Response.success(LmsObjectResponse(result = attachmentDto()))

        val result = repository.addSubmissionFile("submission-1", uploadFile())

        assertTrue(result is Resource.Success)
        assertEquals("FILE", body.captured.kind)
        assertEquals(
            "the staged authenticated route travels verbatim — wrapping it as a CDN path would break it",
            "/api/files/staged/abc-123",
            body.captured.fileUrl,
        )
        assertEquals("jawaban.pdf", body.captured.fileName)
    }

    @Test
    fun `a presigned response with no upload url fails before any byte leaves the device`() = runTest {
        presignedAnswers(uploadUrl = "", previewUrl = "/api/files/staged/abc-123")

        val result = repository.addSubmissionFile("submission-1", uploadFile())

        assertEquals("Gagal mengunggah file (presigned 200)", (result as Resource.Error).message)
        coVerify(exactly = 0) { api.addSubmissionAttachment(any(), any()) }
    }

    @Test
    fun `a storage PUT the bucket refuses is named as a storage failure`() = runTest {
        presignedAnswers(uploadUrl = "https://storage.test/put", previewUrl = "/api/files/staged/abc-123")
        storageAnswers(code = 403)

        val result = repository.addSubmissionFile("submission-1", uploadFile())

        assertEquals("Gagal mengunggah file (storage)", (result as Resource.Error).message)
        coVerify(exactly = 0) { api.addSubmissionAttachment(any(), any()) }
    }

    @Test
    fun `a refused attach call reports the server's own reason`() = runTest {
        presignedAnswers(uploadUrl = "https://storage.test/put", previewUrl = "/api/files/staged/abc-123")
        storageAnswers(code = 200)
        coEvery { api.addSubmissionAttachment(any(), any()) } returns
            errorResponse(400, errorEnvelope(code = "E-160012", message = "Lampiran sudah mencapai batas"))

        val result = repository.addSubmissionFile("submission-1", uploadFile())

        assertEquals("Lampiran sudah mencapai batas (attach/file E-160012 400)", (result as Resource.Error).message)
    }

    @Test
    fun `a link attachment skips presigning entirely`() = runTest {
        coEvery { api.addSubmissionAttachment("submission-1", any()) } returns
            Response.success(LmsObjectResponse(result = attachmentDto(kind = "LINK", linkUrl = "https://drive.test/x")))

        assertTrue(repository.addSubmissionLink("submission-1", "https://drive.test/x") is Resource.Success)
        coVerify(exactly = 0) { api.createPresigned(any()) }
    }

    // ---- which sentence a failure reaches the reader as ----

    /**
     * A write goes through `stepError`: the envelope's `errors[0]` wins over its generic top-level
     * `message`, and the failing step plus both codes are appended so a screenshot is a diagnosis.
     */
    @Test
    fun `a refused turn-in quotes the specific error and traces the step`() = runTest {
        coEvery { api.submitSubmission("submission-1") } returns
            errorResponse(400, errorEnvelope(code = "E-160003", message = "Tugas tidak dapat diubah"))

        val result = repository.submitSubmission("submission-1")

        assertEquals("Tugas tidak dapat diubah (submit E-160003 400)", (result as Resource.Error).message)
    }

    /**
     * E-160004 is the one refusal the screen acts on: a backend older than SG-237 still closes a
     * returned submission at the deadline. It reaches the ViewModel as the fixed message it can
     * recognise, with the usual trace kept for triage.
     */
    @Test
    fun `a write refused for a closed deadline reads as the fixed deadline message`() = runTest {
        coEvery { api.updateSubmission("submission-1", any()) } returns
            errorResponse(400, errorEnvelope(code = "E-160004", message = "Tenggat telah berakhir"))

        val result = repository.saveSubmissionText("submission-1", "<p>Jawaban</p>")

        val message = (result as Resource.Error).message
        assertEquals("${LmsErrors.DEADLINE_CLOSED} (saveText E-160004 400)", message)
        assertTrue(LmsErrors.isDeadlineClosed(message))
    }

    @Test
    fun `a closed deadline is recognised in the CR-prefixed form too`() = runTest {
        coEvery { api.addSubmissionAttachment("submission-1", any()) } returns
            errorResponse(400, errorEnvelope(code = "CR-160004", message = "Tenggat telah berakhir"))

        val result = repository.addSubmissionLink("submission-1", "https://drive.test/x")

        assertTrue(LmsErrors.isDeadlineClosed((result as Resource.Error).message))
    }

    /** A read goes through `ApiErrorEnvelope.displayMessage` instead — same envelope, no step trace. */
    @Test
    fun `a refused read quotes the same error without the step trace`() = runTest {
        coEvery { api.getCourses(any(), any()) } returns
            errorResponse(403, errorEnvelope(code = "E-100005", message = "Anda bukan peserta kelas ini"))

        assertEquals(
            "Anda bukan peserta kelas ini (E-100005)",
            repository.getCourses().error().message,
        )
    }

    /** With no envelope at all there is nothing to quote, so the status decides the sentence. */
    @Test
    fun `a bodiless refusal falls back to the status sentence`() = runTest {
        coEvery { api.getCourses(any(), any()) } returns errorResponse(401, "")

        assertEquals("Sesi telah berakhir, silakan login kembali", repository.getCourses().error().message)
    }

    @Test
    fun `an unreachable server is reported as a connection problem, not a server one`() = runTest {
        coEvery { api.getCourseQuizzes("course-1") } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.getCourseQuizzes("course-1").error().message)
    }

    @Test
    fun `a write that cannot reach the server says so instead of guessing`() = runTest {
        coEvery { api.updateSubmission(any(), any()) } throws IOException("unreachable")

        val result = repository.saveSubmissionText("submission-1", "<p>Jawaban</p>")

        assertEquals("Masalah koneksi internet", (result as Resource.Error).message)
    }

    // ---- the fire-and-forget writes ----

    @Test
    fun `marking a material complete needs no payload back`() = runTest {
        coEvery { api.markMaterialComplete("material-1") } returns Response.success(Unit)

        assertTrue(repository.markMaterialComplete("material-1").emissions().last() is Resource.Success)
    }

    @Test
    fun `a classwork reorder travels as its kind name`() = runTest {
        val body = slot<ReorderClassworkRequestDto>()
        coEvery { api.reorderClasswork("course-1", capture(body)) } returns Response.success(Unit)

        repository.reorderClasswork(
            "course-1",
            listOf(ReorderClassworkEntry(ClassworkKind.ASSIGNMENT, "assignment-1", order = 2, topicId = "topic-1")),
        ).emissions()

        assertEquals(listOf("ASSIGNMENT"), body.captured.items.map { it.kind })
        assertEquals(listOf(2), body.captured.items.map { it.order })
    }

    @Test
    fun `a created draft comes back as the student's own submission`() = runTest {
        coEvery { api.createSubmission("assignment-1", any()) } returns Response.success(
            LmsObjectResponse(result = assignmentSubmissionDto(id = "submission-7", textContent = null)),
        )

        val result = repository.createSubmissionDraft("assignment-1")

        assertEquals("submission-7", (result as Resource.Success).data!!.id)
    }

    /** A 2xx whose body carries no `result` is a successful call the mapper found nothing in. */
    @Test
    fun `a write that answers without a body is a parse failure`() = runTest {
        coEvery { api.unsubmitSubmission("submission-1") } returns Response.success(LmsObjectResponse(result = null))

        assertEquals("Gagal memproses data", (repository.unsubmitSubmission("submission-1") as Resource.Error).message)
    }

    @Test
    fun `a removed attachment reports success with nothing to map`() = runTest {
        coEvery { api.deleteSubmissionAttachment("attachment-1") } returns Response.success(Unit)

        assertTrue(repository.removeSubmissionAttachment("attachment-1") is Resource.Success)
    }

    // ---- the plain list reads ----

    @Test
    fun `the three classwork lists each read their own endpoint`() = runTest {
        coEvery { api.getCourseMaterials("course-1") } returns
            Response.success(LmsListResponse(result = listOf(materialDto(id = "material-1"))))
        coEvery { api.getCourseAssignments("course-1") } returns
            Response.success(LmsListResponse(result = listOf(assignmentDto(id = "assignment-1"))))
        coEvery { api.getCourseTopics("course-1") } returns
            Response.success(LmsListResponse(result = listOf(TopicDto(id = "topic-1", title = "Bab 1", order = 1))))

        assertEquals(listOf("material-1"), repository.getCourseMaterials("course-1").success().map { it.id })
        assertEquals(listOf("assignment-1"), repository.getCourseAssignments("course-1").success().map { it.id })
        assertEquals(listOf("Bab 1"), repository.getCourseTopics("course-1").success().map { it.title })
    }

    @Test
    fun `a quiz row the mapper rejects is dropped from the course list`() = runTest {
        coEvery { api.getCourseQuizzes("course-1") } returns Response.success(
            LmsListResponse(result = listOf(quizDto(id = "quiz-1"), quizDto(id = null))),
        )

        assertEquals(listOf("quiz-1"), repository.getCourseQuizzes("course-1").success().map { it.id })
    }

    @Test
    fun `the single-quiz read maps the same shape as the list`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(title = "Ulangan Harian 1")))

        assertEquals("Ulangan Harian 1", repository.getQuizDetail("quiz-1").success().title)
    }

    @Test
    fun `a quiz without an id is nothing the detail screen could open`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(LmsObjectResponse(result = quizDto(id = null)))

        assertEquals("Gagal memproses data", repository.getQuizDetail("quiz-1").error().message)
    }

    @Test
    fun `reading one attempt back is its own endpoint, taking the attempt id`() = runTest {
        coEvery { api.getQuizAttempt("attempt-9") } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(id = "attempt-9")))

        assertEquals("attempt-9", repository.getQuizAttempt("attempt-9").success().id)
    }

    // ---- the quiz autosave, with something to send ----

    /** `isFlagged` is always sent: omitting it means "leave the stored flag alone", never "clear it". */
    @Test
    fun `a dirty answer is upserted with its per-type response and an explicit flag`() = runTest {
        val body = slot<QuizAutosaveRequestDto>()
        coEvery { api.saveQuizAnswers("attempt-1", capture(body)) } returns Response.success(LmsObjectResponse())

        val result = repository.saveQuizAnswers(
            "attempt-1",
            mapOf("question-1" to AnswerResponse.Essay("Karena turunannya nol")),
            flagged = setOf("question-1"),
            singleDevice = false,
        )

        assertTrue(result is Resource.Success)
        val sent = body.captured.answers.single()
        assertEquals("question-1", sent.quizQuestionId)
        assertTrue(sent.isFlagged)
        assertNotNull(sent.response)
    }

    @Test
    fun `an autosave that stored only part of the batch names the refused question ids`() = runTest {
        coEvery { api.saveQuizAnswers(any(), any()) } returns
            Response.success(LmsObjectResponse(result = AttemptAutosaveResultDto(refusedQuestionIds = listOf("question-1"))))

        val result =
            repository.saveQuizAnswers("attempt-1", mapOf("question-1" to AnswerResponse.Essay("x")), emptySet(), singleDevice = false)

        assertEquals(setOf("question-1"), (result as Resource.Success).data)
    }

    /** A 204 has no body and refused nothing. */
    @Test
    fun `an autosave answered with no body refused nothing`() = runTest {
        coEvery { api.saveQuizAnswers(any(), any()) } returns Response.success<LmsObjectResponse<AttemptAutosaveResultDto>>(204, null)

        val result =
            repository.saveQuizAnswers("attempt-1", mapOf("question-1" to AnswerResponse.Essay("x")), emptySet(), singleDevice = false)

        assertEquals(emptySet<String>(), (result as Resource.Success).data)
    }

    @Test
    fun `an answer for a question nobody flagged travels with the flag cleared`() = runTest {
        val body = slot<QuizAutosaveRequestDto>()
        coEvery { api.saveQuizAnswers("attempt-1", capture(body)) } returns Response.success(LmsObjectResponse())

        repository.saveQuizAnswers("attempt-1", mapOf("question-1" to AnswerResponse.Essay("Jawaban")), emptySet(), singleDevice = false)

        assertFalse(body.captured.answers.single().isFlagged)
    }

    @Test
    fun `a refused autosave quotes the server and traces the step`() = runTest {
        coEvery { api.saveQuizAnswers(any(), any()) } returns
            errorResponse(400, errorEnvelope(code = "E-170008", message = "Percobaan sudah ditutup"))

        val result =
            repository.saveQuizAnswers("attempt-1", mapOf("question-1" to AnswerResponse.Essay("x")), emptySet(), singleDevice = false)

        assertEquals("Percobaan sudah ditutup (quiz/autosave E-170008 400)", (result as Resource.Error).message)
    }

    @Test
    fun `an autosave that cannot reach the server is a connection problem`() = runTest {
        coEvery { api.saveQuizAnswers(any(), any()) } throws IOException("unreachable")

        val result =
            repository.saveQuizAnswers("attempt-1", mapOf("question-1" to AnswerResponse.Essay("x")), emptySet(), singleDevice = false)

        assertEquals("Masalah koneksi internet", (result as Resource.Error).message)
    }

    // ---- the quiz refusals, which is where the envelope earns its keep ----

    /**
     * The envelope's own message is the only thing that separates "kuis belum dibuka" from "batas
     * percobaan habis" — both arrive as a plain 400/409 with no other distinguishing mark.
     */
    @Test
    fun `a refused start says which of the two refusals it was`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            errorResponse(409, errorEnvelope(code = "E-170005", message = "Batas percobaan telah tercapai"))

        assertEquals(
            "Batas percobaan telah tercapai (quiz/start E-170005 409)",
            repository.startOrResumeQuizAttempt("quiz-1").error().message,
        )
    }

    @Test
    fun `an attempt the mapper cannot decode is a parse failure, not a start failure`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } returns
            Response.success(LmsObjectResponse(result = quizDto(myLastAttempt = null)))
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns
            Response.success(LmsObjectResponse(result = quizAttemptDetailDto(quiz = null)))

        assertEquals("Gagal memproses data", repository.startOrResumeQuizAttempt("quiz-1").error().message)
    }

    @Test
    fun `a start with no connection and a start against a broken server are told apart`() = runTest {
        coEvery { api.getQuizDetail("quiz-1") } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.startOrResumeQuizAttempt("quiz-1").error().message)

        coEvery { api.getQuizDetail("quiz-1") } throws httpException(503)
        assertEquals("Terjadi kesalahan server", repository.startOrResumeQuizAttempt("quiz-1").error().message)
    }

    @Test
    fun `a refused quiz submit quotes the server and traces the step`() = runTest {
        coEvery { api.submitQuizAttempt("attempt-1") } returns
            errorResponse(400, errorEnvelope(code = "E-170009", message = "Percobaan sudah dikumpulkan"))

        assertEquals(
            "Percobaan sudah dikumpulkan (quiz/submit E-170009 400)",
            repository.submitQuizAttempt("attempt-1", singleDevice = false).error().message,
        )
    }

    @Test
    fun `a quiz submit that answers with nothing to map is a parse failure`() = runTest {
        coEvery { api.submitQuizAttempt("attempt-1") } returns Response.success(LmsObjectResponse(result = null))

        assertEquals("Gagal memproses data", repository.submitQuizAttempt("attempt-1", singleDevice = false).error().message)
    }

    @Test
    fun `a quiz submit with no connection is not blamed on the server`() = runTest {
        coEvery { api.submitQuizAttempt("attempt-1") } throws IOException("unreachable")

        assertEquals("Masalah koneksi internet", repository.submitQuizAttempt("attempt-1", singleDevice = false).error().message)
    }

    // ---- the tugas read's own failure paths ----

    @Test
    fun `a tugas the server refuses is reported with the envelope's reason`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns
            errorResponse(403, errorEnvelope(code = "E-160001", message = "Anda bukan peserta kelas ini"))

        assertEquals(
            "Anda bukan peserta kelas ini (E-160001)",
            repository.getAssignmentDetail("assignment-1").error().message,
        )
    }

    @Test
    fun `a tugas body with no result is a parse failure`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } returns Response.success(LmsObjectResponse(result = null))

        assertEquals("Gagal memproses data", repository.getAssignmentDetail("assignment-1").error().message)
    }

    @Test
    fun `a tugas read separates a dropped connection from a broken server`() = runTest {
        coEvery { api.getAssignmentDetail("assignment-1") } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.getAssignmentDetail("assignment-1").error().message)

        coEvery { api.getAssignmentDetail("assignment-1") } throws httpException(500)
        assertEquals("Terjadi kesalahan server", repository.getAssignmentDetail("assignment-1").error().message)
    }

    // ---- the shared failure shapes ----

    @Test
    fun `a list read separates a broken server from an unexpected fault`() = runTest {
        coEvery { api.getCourseTopics("course-1") } throws httpException(502)
        assertEquals("Terjadi kesalahan server", repository.getCourseTopics("course-1").error().message)

        coEvery { api.getCourseTopics("course-1") } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.getCourseTopics("course-1").error().message)
    }

    @Test
    fun `an object read tells a dropped connection and a broken server apart`() = runTest {
        coEvery { api.getCourseDetail("course-1") } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.getCourseDetail("course-1").error().message)

        coEvery { api.getCourseDetail("course-1") } throws httpException(500)
        assertEquals("Terjadi kesalahan server", repository.getCourseDetail("course-1").error().message)
    }

    @Test
    fun `a refused fire-and-forget write reports the status it was refused with`() = runTest {
        coEvery { api.markMaterialComplete("material-1") } returns errorResponse(403, "")
        assertEquals("Anda tidak memiliki akses", repository.markMaterialComplete("material-1").error().message)

        coEvery { api.markMaterialComplete("material-1") } throws IOException("unreachable")
        assertEquals("Masalah koneksi internet", repository.markMaterialComplete("material-1").error().message)
    }

    /** A 5xx is the server's problem; anything else is nobody's fault the reader could act on. */
    @Test
    fun `a bodiless server fault and a bodiless oddity get their own sentences`() = runTest {
        coEvery { api.getCourses(any(), any()) } returns errorResponse(503, "")
        assertEquals("Terjadi kesalahan server", repository.getCourses().error().message)

        coEvery { api.getCourses(any(), any()) } returns errorResponse(418, "")
        assertEquals("Terjadi kesalahan tidak terduga", repository.getCourses().error().message)
    }

    @Test
    fun `a storage PUT that throws fails the upload rather than the app`() = runTest {
        presignedAnswers(uploadUrl = "https://storage.test/put", previewUrl = "/api/files/staged/abc-123")
        val call = mockk<Call>()
        every { uploadClient.newCall(any()) } returns call
        every { call.execute() } throws IOException("connection reset")

        val result = repository.addSubmissionFile("submission-1", uploadFile())

        assertEquals("Gagal mengunggah file (storage)", (result as Resource.Error).message)
    }

    @Test
    fun `an attachment write with no connection says so`() = runTest {
        coEvery { api.addSubmissionAttachment(any(), any()) } throws IOException("unreachable")
        assertEquals(
            "Masalah koneksi internet",
            (repository.addSubmissionLink("submission-1", "https://drive.test/x") as Resource.Error).message,
        )

        coEvery { api.deleteSubmissionAttachment(any()) } throws IOException("unreachable")
        assertEquals(
            "Masalah koneksi internet",
            (repository.removeSubmissionAttachment("attachment-1") as Resource.Error).message,
        )
    }

    @Test
    fun `an attach call that answers with nothing to map is a parse failure`() = runTest {
        coEvery { api.addSubmissionAttachment(any(), any()) } returns Response.success(LmsObjectResponse(result = null))

        assertEquals(
            "Gagal memproses data",
            (repository.addSubmissionLink("submission-1", "https://drive.test/x") as Resource.Error).message,
        )
    }

    @Test
    fun `a presigning step that throws is reported, not swallowed`() = runTest {
        coEvery { api.createPresigned(any()) } throws IOException("unreachable")

        assertEquals(
            "Masalah koneksi internet",
            (repository.addSubmissionFile("submission-1", uploadFile()) as Resource.Error).message,
        )
    }

    // ---- helpers ----

    /** Retrofit's own wrapper — what the client throws when a call is not handed back as a body. */
    private fun httpException(code: Int): HttpException =
        HttpException(Response.error<Unit>(code, "".toResponseBody("application/json".toMediaType())))

    private fun presignedAnswers(uploadUrl: String, previewUrl: String) {
        coEvery { api.createPresigned(any()) } returns Response.success(
            PresignedResponseDto(
                result = PresignedResultDto(uploadUrl = uploadUrl, previewUrl = previewUrl, key = "staged/abc-123"),
            ),
        )
    }

    /** The auth-stripped upload client, answering [code] to the storage PUT. */
    private fun storageAnswers(code: Int) {
        val call = mockk<Call>()
        every { uploadClient.newCall(any()) } returns call
        every { call.execute() } returns OkHttpResponse.Builder()
            .request(Request.Builder().url("https://storage.test/put").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code < 400) "OK" else "Forbidden")
            .body("".toResponseBody())
            .build()
    }

    private suspend fun <T> Flow<Resource<T>>.emissions(): List<Resource<T>> = toList()

    private suspend fun <T> Flow<Resource<T>>.success(): T = (emissions().last() as Resource.Success).data!!

    private suspend fun <T> Flow<Resource<T>>.error(): Resource.Error<T> = emissions().last() as Resource.Error<T>

    private companion object {
        const val ME = "student-b"
    }
}
