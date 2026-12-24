package com.android.feature.lms

import android.text.Spanned
import android.util.Log
import androidx.core.text.HtmlCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.android.feature.lms.data.remote.dto.AssignmentDetailDto
import com.android.feature.lms.data.remote.dto.AssignmentDto
import com.android.feature.lms.data.remote.dto.CourseGroupDto
import com.android.feature.lms.data.remote.dto.AssignmentSubmissionDto
import com.android.feature.lms.data.remote.dto.AttachmentDto
import com.android.feature.lms.data.remote.dto.CourseDto
import com.android.feature.lms.data.remote.dto.CourseOwnerDto
import com.android.feature.lms.data.remote.dto.GroupSetDto
import com.android.feature.lms.data.remote.dto.MaterialDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDto
import com.android.feature.lms.data.remote.dto.QuizAttemptQuizDto
import com.android.feature.lms.data.remote.dto.QuizDto
import com.android.feature.lms.data.remote.dto.QuizLastAttemptDto
import com.android.feature.lms.data.remote.dto.SubmissionSummaryDto
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.CourseGroup
import com.android.feature.lms.domain.model.AttachmentKind
import com.android.feature.lms.domain.model.Course
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.GroupMember
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialDetail
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptQuizRef
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizLastAttempt
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.Submission
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.domain.model.Topic
import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.repository.LmsRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/*
 * Shared fixtures for :feature:lms — the student surface and the LMS data layer under it.
 *
 * The teacher surface has its own repository, its own mappers and nothing in common with the flows
 * below, so nothing here reaches into it.
 */

// ---- Android stubs the JVM classpath does not carry -------------------------------------------

/**
 * `android.util.Log` is a throwing stub on this module's JVM classpath — `:feature:lms` does not set
 * `unitTests.isReturnDefaultValues` — and [com.android.feature.lms.data.repository.LmsRepositoryImpl]
 * logs on nearly every failure path, so an unstubbed diagnostic fails the test at the log line rather
 * than at the assertion. Both 3-arg overloads are included: the repository logs the throwable too.
 */
fun silenceAndroidLog() {
    mockkStatic(Log::class)
    every { Log.v(any(), any<String>()) } returns 0
    every { Log.d(any(), any<String>()) } returns 0
    every { Log.i(any(), any<String>()) } returns 0
    every { Log.w(any(), any<String>()) } returns 0
    every { Log.w(any(), any<String>(), any()) } returns 0
    every { Log.e(any(), any<String>()) } returns 0
    every { Log.e(any(), any<String>(), any()) } returns 0
}

/**
 * `SubmissionAnswerText.toPlain` flattens the server's HTML through `HtmlCompat`, which needs an
 * Android runtime. The tugas ViewModel calls it on every server read, so it has to answer with
 * something: the source string itself, which is what a plain-text answer round-trips to anyway.
 *
 * A null or blank `textContent` never reaches `HtmlCompat` at all (`toPlain` short-circuits), so
 * only the tests that put words on the server need this.
 */
fun stubHtmlCompat() {
    mockkStatic(HtmlCompat::class)
    every { HtmlCompat.fromHtml(any(), any()) } answers {
        val html = firstArg<String>()
        val spanned = mockk<Spanned>()
        every { spanned.toString() } returns html
        spanned
    }
}

// ---- scheduler plumbing -----------------------------------------------------------------------

/**
 * Collects everything a `Channel`-backed effect flow emits from now on.
 *
 * Most of these channels are rendezvous ones, so `trySend` drops the effect unless a receiver is
 * already suspended on it — the collector has to be running *before* the intent is called, and it
 * has to be unconfined, or the emission and the assertion never meet.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/**
 * `runTest`, plus the one piece of cleanup a ticking ViewModel makes mandatory.
 *
 * `QuizAttemptViewModel` runs a `while (isActive) { … delay(1000) }` countdown in `viewModelScope`,
 * which is not a child of the test's scope. `runTest` ends by draining the scheduler until it is
 * idle — something a ticker that reschedules itself every second never allows — so the test spins
 * forever *after* its last assertion has already passed. Cancelling the scope is what a cleared
 * ViewModel does anyway; the countdown is simply what makes forgetting it fatal.
 *
 * [built] is read in the `finally`, so a test can keep adding to it while it runs.
 */
fun tickingViewModelTest(built: List<ViewModel>, body: suspend TestScope.() -> Unit) = runTest {
    try {
        body()
    } finally {
        built.forEach { it.viewModelScope.cancel() }
    }
}

// ---- wire helpers -----------------------------------------------------------------------------

/** A non-2xx Retrofit response carrying [body] as its error body. */
fun <T> errorResponse(code: Int, body: String = ""): Response<T> =
    Response.error(code, body.toResponseBody("application/json".toMediaType()))

/**
 * The backend's failure envelope: a generic top-level `message` plus the specific `errors[0]` that
 * carries the stable `E-<dd><nnnn>` registry code (Core CR-457).
 */
fun errorEnvelope(
    code: String = "E-160003",
    field: String = "_root",
    message: String = "Tenggat tugas sudah lewat",
    topLevel: String = "Request failed",
): String = """
    {"success":false,"message":"$topLevel","errors":[{"code":"$code","field":"$field","message":"$message"}]}
""".trimIndent()

// ---- DTO builders -----------------------------------------------------------------------------

/** The flat shape: every field on the DTO's own key, no nested objects. */
fun courseDto(
    id: String? = "course-1",
    title: String? = "Matematika Peminatan",
    name: String? = null,
    subject: String? = "Matematika",
    subjectName: String? = null,
    className: String? = "XII IPA 1",
    rombel: String? = null,
    teacherName: String? = "Sri Wahyuni",
    ownerName: String? = null,
    status: String? = "ACTIVE",
    grade: Int? = 12,
    academicYear: String? = "2026/2027",
    coverImage: String? = null,
    materialCount: Int? = 4,
    assignmentCount: Int? = 2,
    description: String? = "Kelas pengayaan",
) = CourseDto(
    id = id,
    title = title,
    name = name,
    subject = subject,
    subjectName = subjectName,
    className = className,
    rombel = rombel,
    teacherName = teacherName,
    ownerName = ownerName,
    status = status,
    grade = grade,
    academicYear = academicYear,
    coverImage = coverImage,
    materialCount = materialCount,
    assignmentCount = assignmentCount,
    description = description,
)

fun materialDto(
    id: String? = "material-1",
    title: String? = "Turunan Fungsi",
    type: String? = "PDF",
    topicId: String? = "topic-1",
    order: Int? = 2,
    isCompleted: Boolean? = null,
    completed: Boolean? = null,
    content: String? = null,
    fileUrl: String? = "materials/turunan.pdf",
    fileName: String? = "turunan.pdf",
    linkUrl: String? = null,
    attachments: List<AttachmentDto>? = null,
    authorName: String? = "Sri Wahyuni",
    createdAt: String? = "2026-08-01T00:00:00Z",
) = MaterialDto(
    id = id,
    title = title,
    type = type,
    topicId = topicId,
    order = order,
    completed = completed,
    isCompleted = isCompleted,
    content = content,
    fileUrl = fileUrl,
    fileName = fileName,
    linkUrl = linkUrl,
    attachments = attachments,
    authorName = authorName,
    createdAt = createdAt,
)

fun attachmentDto(
    id: String? = "attachment-1",
    name: String? = "jawaban.pdf",
    kind: String? = "FILE",
    fileUrl: String? = "submissions/jawaban.pdf",
    linkUrl: String? = null,
    mimeType: String? = "application/pdf",
) = AttachmentDto(
    id = id,
    name = name,
    kind = kind,
    fileUrl = fileUrl,
    linkUrl = linkUrl,
    mimeType = mimeType,
)

fun assignmentDto(
    id: String? = "assignment-1",
    title: String? = "Latihan Turunan",
    dueAt: String? = FAR_FUTURE,
    points: Int? = 100,
    status: String? = "PUBLISHED",
    topicId: String? = "topic-1",
    order: Int? = 1,
    mySubmission: SubmissionSummaryDto? = null,
) = AssignmentDto(
    id = id,
    title = title,
    dueAt = dueAt,
    points = points,
    status = status,
    topicId = topicId,
    order = order,
    mySubmission = mySubmission,
)

fun assignmentDetailDto(
    id: String? = "assignment-1",
    title: String? = "Latihan Turunan",
    instructions: String? = "<p>Kerjakan nomor 1-5</p>",
    dueAt: String? = FAR_FUTURE,
    points: Int? = 100,
    allowLate: Boolean? = false,
    attachments: List<AttachmentDto>? = null,
    mySubmission: SubmissionSummaryDto? = null,
    groupSet: GroupSetDto? = null,
) = AssignmentDetailDto(
    id = id,
    title = title,
    instructions = instructions,
    dueAt = dueAt,
    points = points,
    allowLate = allowLate,
    attachments = attachments,
    mySubmission = mySubmission,
    groupSet = groupSet,
)

fun groupSetDto() = GroupSetDto(id = "set-1", name = "Kelompok Proyek")

fun courseGroupDto(
    id: String? = "group-1",
    name: String? = "Kelompok 1",
    members: List<CourseOwnerDto>? = listOf(
        CourseOwnerDto(id = "student-a", name = "Ani"),
        CourseOwnerDto(id = "student-b", name = "Budi"),
    ),
) = CourseGroupDto(id = id, name = name, members = members)

fun submissionSummaryDto(
    id: String? = "submission-1",
    status: String? = "DRAFT",
    score: Double? = null,
    submittedAt: String? = null,
) = SubmissionSummaryDto(id = id, status = status, score = score, submittedAt = submittedAt)

fun assignmentSubmissionDto(
    id: String? = "submission-1",
    status: String? = "DRAFT",
    textContent: String? = "<p>Jawaban saya</p>",
    submittedAt: String? = null,
    score: Double? = null,
    feedback: String? = null,
    attachments: List<AttachmentDto>? = listOf(attachmentDto()),
    group: CourseGroupDto? = null,
    submittedBy: CourseOwnerDto? = null,
) = AssignmentSubmissionDto(
    id = id,
    status = status,
    textContent = textContent,
    submittedAt = submittedAt,
    score = score,
    feedback = feedback,
    attachments = attachments,
    group = group,
    submittedBy = submittedBy,
)

fun quizDto(
    id: String? = "quiz-1",
    courseId: String? = "course-1",
    title: String? = "Ulangan Harian 1",
    status: String? = "PUBLISHED",
    dueAt: String? = FAR_FUTURE,
    durationMinutes: Int? = 30,
    maxAttempts: Int? = 2,
    enforceIntegrity: Boolean? = null,
    myLastAttempt: QuizLastAttemptDto? = null,
    groupSet: GroupSetDto? = null,
    singleDevice: Boolean? = null,
    requireLocation: Boolean? = null,
    allowBrowser: Boolean? = null,
) = QuizDto(
    id = id,
    courseId = courseId,
    title = title,
    status = status,
    dueAt = dueAt,
    durationMinutes = durationMinutes,
    maxAttempts = maxAttempts,
    enforceIntegrity = enforceIntegrity,
    myLastAttempt = myLastAttempt,
    groupSet = groupSet,
    singleDevice = singleDevice,
    requireLocation = requireLocation,
    allowBrowser = allowBrowser,
)

fun quizAttemptDto(
    id: String? = "attempt-1",
    quizId: String? = "quiz-1",
    attemptNumber: Int? = 1,
    status: String? = "SUBMITTED",
    startedAt: String? = "2026-08-01T07:00:00Z",
    submittedAt: String? = "2026-08-01T07:20:00Z",
    totalScore: Int? = 80,
    startedBy: CourseOwnerDto? = null,
    isOwn: Boolean? = null,
) = QuizAttemptDto(
    id = id,
    quizId = quizId,
    attemptNumber = attemptNumber,
    status = status,
    startedAt = startedAt,
    submittedAt = submittedAt,
    totalScore = totalScore,
    startedBy = startedBy,
    isOwn = isOwn,
)

fun quizAttemptDetailDto(
    id: String? = "attempt-1",
    quizId: String? = "quiz-1",
    attemptNumber: Int? = 1,
    status: String? = "IN_PROGRESS",
    startedAt: String? = "2026-08-01T07:00:00Z",
    quiz: QuizAttemptQuizDto? = QuizAttemptQuizDto(id = "quiz-1", title = "Ulangan Harian 1"),
) = QuizAttemptDetailDto(
    id = id,
    quizId = quizId,
    attemptNumber = attemptNumber,
    status = status,
    startedAt = startedAt,
    quiz = quiz,
)

// ---- domain builders --------------------------------------------------------------------------

fun course(
    id: String = "course-1",
    name: String = "Matematika Peminatan",
    subject: String = "Matematika",
) = Course(
    id = id,
    name = name,
    subject = subject,
    className = "XII IPA 1",
    teacherName = "Sri Wahyuni",
    materialCount = 4,
    assignmentCount = 2,
)

fun courseDetail(id: String = "course-1", name: String = "Matematika Peminatan") = CourseDetail(
    id = id,
    name = name,
    subject = "Matematika",
    className = "XII IPA 1",
    teacherName = "Sri Wahyuni",
    description = "Kelas pengayaan",
)

fun material(
    id: String = "material-1",
    topicId: String? = "topic-1",
    order: Int = 1,
    isCompleted: Boolean = false,
) = Material(
    id = id,
    title = "Turunan Fungsi",
    type = MaterialType.PDF,
    topicId = topicId,
    order = order,
    isCompleted = isCompleted,
)

fun materialDetail(id: String = "material-1", isCompleted: Boolean = false) = MaterialDetail(
    id = id,
    title = "Turunan Fungsi",
    type = MaterialType.PDF,
    contentHtml = "",
    fileUrl = "https://cdn.test/turunan.pdf",
    fileName = "turunan.pdf",
    linkUrl = "",
    attachments = emptyList(),
    isCompleted = isCompleted,
    authorName = "Sri Wahyuni",
    createdAt = "2026-08-01T00:00:00Z",
)

fun topic(id: String = "topic-1", order: Int = 1) = Topic(id = id, title = "Bab 1", order = order)

fun assignment(
    id: String = "assignment-1",
    topicId: String? = "topic-1",
    order: Int = 1,
    status: SubmissionStatus = SubmissionStatus.NOT_SUBMITTED,
) = Assignment(
    id = id,
    title = "Latihan Turunan",
    dueDate = FAR_FUTURE,
    points = 100,
    status = status,
    topicId = topicId,
    order = order,
)

fun attachment(
    id: String = "attachment-1",
    name: String = "jawaban.pdf",
    kind: AttachmentKind = AttachmentKind.FILE,
    url: String = "https://cdn.test/jawaban.pdf",
    mimeType: String = "application/pdf",
) = LmsAttachment(id = id, name = name, url = url, kind = kind, mimeType = mimeType)

fun submission(
    id: String = "submission-1",
    status: SubmissionStatus = SubmissionStatus.DRAFT,
    textContent: String? = null,
    attachments: List<LmsAttachment> = emptyList(),
    submittedAt: String? = null,
    grade: Double? = null,
    group: CourseGroup? = null,
) = Submission(
    id = id,
    status = status,
    grade = grade,
    submittedAt = submittedAt,
    textContent = textContent,
    attachments = attachments,
    group = group,
)

fun assignmentGroup(
    id: String = "group-1",
    memberNames: List<String> = listOf("Ani", "Budi"),
) = CourseGroup(
    id = id,
    name = "Kelompok 1",
    members = memberNames.map { GroupMember(id = it.lowercase(), name = it, imageUrl = "") },
)

fun assignmentDetail(
    id: String = "assignment-1",
    dueDate: String? = FAR_FUTURE,
    allowLate: Boolean = false,
    attachments: List<LmsAttachment> = emptyList(),
    submission: Submission? = null,
    groupSetName: String? = null,
    group: CourseGroup? = null,
    hasOwnRosterRow: Boolean = false,
) = AssignmentDetail(
    id = id,
    title = "Latihan Turunan",
    instructionsHtml = "<p>Kerjakan nomor 1-5</p>",
    dueDate = dueDate,
    points = 100,
    allowLate = allowLate,
    attachments = attachments,
    submission = submission,
    groupSetName = groupSetName,
    group = group,
    hasOwnRosterRow = hasOwnRosterRow,
)

fun quiz(
    id: String = "quiz-1",
    status: QuizStatus = QuizStatus.PUBLISHED,
    dueAt: String? = FAR_FUTURE,
    maxAttempts: Int = 2,
    isLocked: Boolean = false,
    passingScore: Int? = 70,
    durationMinutes: Int? = 30,
    myLastAttempt: QuizLastAttempt? = null,
    requiresPasscode: Boolean = false,
    enforceIntegrity: Boolean = false,
    appSwitchLimit: Int = 0,
    groupSetName: String? = null,
    myGroup: CourseGroup? = null,
    usedAttemptCount: Int? = null,
    requireLocation: Boolean = false,
    allowBrowser: Boolean = true,
) = Quiz(
    id = id,
    courseId = "course-1",
    topicId = "topic-1",
    title = "Ulangan Harian 1",
    descriptionHtml = null,
    status = status,
    openAt = null,
    dueAt = dueAt,
    isLocked = isLocked,
    durationMinutes = durationMinutes,
    maxAttempts = maxAttempts,
    showResults = true,
    showPoints = true,
    passingScore = passingScore,
    order = 1,
    questionCount = 2,
    totalPoints = 100,
    myAttemptCount = 0,
    myLastAttempt = myLastAttempt,
    requiresPasscode = requiresPasscode,
    enforceIntegrity = enforceIntegrity,
    appSwitchLimit = appSwitchLimit,
    isStrict = requiresPasscode || enforceIntegrity,
    requireLocation = requireLocation,
    allowBrowser = allowBrowser,
    groupSetName = groupSetName,
    myGroup = myGroup,
    usedAttemptCount = usedAttemptCount,
)

/** A group quiz as a student in "Kelompok 1" sees it, the group having used [usedAttemptCount]. */
fun groupQuiz(
    maxAttempts: Int = 2,
    usedAttemptCount: Int = 0,
    inGroup: Boolean = true,
    myLastAttempt: QuizLastAttempt? = null,
) = quiz(
    maxAttempts = maxAttempts,
    myLastAttempt = myLastAttempt,
    groupSetName = "Kelompok Proyek",
    myGroup = if (inGroup) {
        CourseGroup(
            id = "group-1",
            name = "Kelompok 1",
            members = listOf(
                GroupMember(id = "student-a", name = "Ani", imageUrl = ""),
                GroupMember(id = "student-b", name = "Budi", imageUrl = ""),
            ),
        )
    } else {
        null
    },
    usedAttemptCount = usedAttemptCount,
)

/** The SG-245 "Ketat" preset as a student sees it: a code, integrity with 3 leaves, 1 attempt. */
fun strictQuiz(
    requiresPasscode: Boolean = true,
    enforceIntegrity: Boolean = true,
    appSwitchLimit: Int = 3,
) = quiz(
    maxAttempts = 1,
    requiresPasscode = requiresPasscode,
    enforceIntegrity = enforceIntegrity,
    appSwitchLimit = appSwitchLimit,
)

fun quizAttemptSummary(
    id: String = "attempt-1",
    attemptNumber: Int = 1,
    status: QuizAttemptStatus = QuizAttemptStatus.SUBMITTED,
    totalScore: Int? = 80,
    startedByName: String? = null,
    isOwn: Boolean = true,
) = QuizAttemptSummary(
    id = id,
    quizId = "quiz-1",
    attemptNumber = attemptNumber,
    status = status,
    startedAt = "2026-08-01T07:00:00Z",
    submittedAt = "2026-08-01T07:20:00Z",
    totalScore = totalScore,
    startedByName = startedByName,
    isOwn = isOwn,
)

fun quizRef(
    durationMinutes: Int? = null,
    dueAt: String? = null,
    showResults: Boolean = true,
    showPoints: Boolean = true,
    passingScore: Int? = 70,
    enforceIntegrity: Boolean = false,
    appSwitchLimit: Int = 0,
    singleDevice: Boolean = false,
    requireLocation: Boolean = false,
) = QuizAttemptQuizRef(
    id = "quiz-1",
    title = "Ulangan Harian 1",
    durationMinutes = durationMinutes,
    dueAt = dueAt,
    showResults = showResults,
    showPoints = showPoints,
    passingScore = passingScore,
    totalPoints = 100,
    enforceIntegrity = enforceIntegrity,
    appSwitchLimit = appSwitchLimit,
    singleDevice = singleDevice,
    requireLocation = requireLocation,
)

fun quizAttemptDetail(
    id: String = "attempt-1",
    status: QuizAttemptStatus = QuizAttemptStatus.IN_PROGRESS,
    startedAt: String? = "2026-08-01T07:00:00Z",
    totalScore: Int? = null,
    quiz: QuizAttemptQuizRef = quizRef(),
    questions: List<Question> = emptyList(),
    answers: Map<String, AnswerResponse> = emptyMap(),
    flagged: Set<String> = emptySet(),
    grading: Map<String, AnswerGrading> = emptyMap(),
    appSwitchCount: Int = 0,
) = QuizAttemptDetail(
    id = id,
    quizId = "quiz-1",
    attemptNumber = 1,
    status = status,
    startedAt = startedAt,
    submittedAt = null,
    totalScore = totalScore,
    quiz = quiz,
    questions = questions,
    answers = answers,
    flagged = flagged,
    grading = grading,
    appSwitchCount = appSwitchCount,
)

fun appSwitchResult(appSwitchCount: Int = 1, remainingWarnings: Int = 2, locked: Boolean = false) =
    AppSwitchResult(appSwitchCount, remainingWarnings, locked)

fun essayQuestion(id: String = "question-1", order: Int = 1) =
    Question(id = id, order = order, type = QuestionType.ESSAY, text = "Jelaskan turunan.", points = 10)

fun choiceQuestion(id: String = "question-1", order: Int = 1) = Question(
    id = id,
    order = order,
    type = QuestionType.MULTIPLE_CHOICE,
    text = "Berapa 2 + 2?",
    options = listOf(QuestionOption("opt-a", "3"), QuestionOption("opt-b", "4")),
    points = 10,
)

/** Pilihan Ganda Kompleks with three options, two of them correct, so the server stores at most two picks. */
fun multipleAnswerQuestion(id: String = "question-1", order: Int = 1) = Question(
    id = id,
    order = order,
    type = QuestionType.MULTIPLE_ANSWER,
    text = "Manakah yang termasuk bilangan prima?",
    options = listOf(QuestionOption("opt-a", "2"), QuestionOption("opt-b", "3"), QuestionOption("opt-c", "4")),
    points = 10,
    pickLimit = 2,
)

/** ORDERING is the type whose *untouched* response already counts as answered — see `initialResponseFor`. */
fun orderingQuestion(id: String = "question-1", order: Int = 1) = Question(
    id = id,
    order = order,
    type = QuestionType.ORDERING,
    text = "Urutkan langkah pengerjaan.",
    orderingItems = listOf(
        QuestionOption("item-a", "Tentukan fungsi"),
        QuestionOption("item-b", "Turunkan"),
        QuestionOption("item-c", "Sederhanakan"),
    ),
    points = 10,
)

fun uploadFile(
    bytes: ByteArray = ByteArray(8),
    fileName: String = "jawaban.pdf",
    mimeType: String = "application/pdf",
) = UploadFile(bytes = bytes, fileName = fileName, mimeType = mimeType)

/** Far enough out that a deadline built on it is open for the life of this codebase. */
const val FAR_FUTURE = "2099-12-31T23:59:59Z"

/** Long past, for the closed-window half of every deadline gate. */
const val LONG_PAST = "2020-01-01T00:00:00Z"

// ---- the repository, faked ---------------------------------------------------------------------

/**
 * An [LmsRepository] that answers from settable lambdas and records what it was asked for.
 *
 * [calls] is what the ViewModel tests assert the *absence* of as often as the presence: opening a
 * tugas and leaving must not create a server-side DRAFT, and a course header must not be re-read
 * once it is on screen.
 */
class FakeLmsRepository : LmsRepository {

    /** Every call in order, by name — the fan-out counts and the "never wrote" assertions read this. */
    val calls = mutableListOf<String>()

    /** Set to hold every *flow* read after its `Loading` until it is completed. */
    var inFlight: CompletableDeferred<Unit>? = null

    /** Set to park every suspending *write* until it is completed — the "still saving" state. */
    var writeGate: CompletableDeferred<Unit>? = null

    var coursesAnswer: () -> Resource<List<Course>> = { Resource.Success(listOf(course())) }
    var courseDetailAnswer: () -> Resource<CourseDetail> = { Resource.Success(courseDetail()) }
    var materialsAnswer: () -> Resource<List<Material>> = { Resource.Success(listOf(material())) }
    var topicsAnswer: () -> Resource<List<Topic>> = { Resource.Success(listOf(topic())) }
    var assignmentsAnswer: () -> Resource<List<Assignment>> = { Resource.Success(listOf(assignment())) }
    var quizzesAnswer: () -> Resource<List<Quiz>> = { Resource.Success(listOf(quiz())) }
    var materialDetailAnswer: () -> Resource<MaterialDetail> = { Resource.Success(materialDetail()) }
    var markCompleteAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }
    var assignmentDetailAnswer: () -> Resource<AssignmentDetail> = { Resource.Success(assignmentDetail()) }
    var reorderAnswer: (List<ReorderClassworkEntry>) -> Resource<Unit> = { Resource.Success(Unit) }

    var locationReportAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }

    var createDraftAnswer: () -> Resource<Submission> = { Resource.Success(submission()) }
    var saveTextAnswer: (String) -> Resource<Submission> = { Resource.Success(submission(textContent = it)) }
    var addFileAnswer: () -> Resource<LmsAttachment> = { Resource.Success(attachment()) }
    var addLinkAnswer: () -> Resource<LmsAttachment> =
        { Resource.Success(attachment(id = "attachment-link", kind = AttachmentKind.LINK)) }
    var removeAttachmentAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }
    var submitAnswer: () -> Resource<Submission> =
        { Resource.Success(submission(status = SubmissionStatus.SUBMITTED, submittedAt = "2026-08-20T09:00:00Z")) }
    var unsubmitAnswer: () -> Resource<Submission> = { Resource.Success(submission()) }

    var quizDetailAnswer: () -> Resource<Quiz> = { Resource.Success(quiz()) }
    var quizAttemptsAnswer: () -> Resource<List<QuizAttemptSummary>> = { Resource.Success(emptyList()) }
    var startAttemptAnswer: () -> Resource<QuizAttemptDetail> = { Resource.Success(quizAttemptDetail()) }
    var getAttemptAnswer: () -> Resource<QuizAttemptDetail> = { Resource.Success(quizAttemptDetail()) }
    var saveQuizAnswersAnswer: () -> Resource<Set<String>> = { Resource.Success(emptySet()) }
    var submitQuizAnswer: () -> Resource<QuizAttemptDetail> =
        { Resource.Success(quizAttemptDetail(status = QuizAttemptStatus.SUBMITTED, totalScore = 80)) }
    var appSwitchAnswer: () -> Resource<AppSwitchResult> = { Resource.Success(appSwitchResult()) }
    val appSwitchReportIds = mutableListOf<String>()

    /** What each save and submit was told about the quiz being bound to one device, in order. */
    val singleDeviceFlags = mutableListOf<Boolean>()

    /** The passcode each start carried, in order (null for a start without one). */
    val startPasscodes = mutableListOf<String?>()

    /** Whether each start asked for the last attempt back rather than a new one, in order. */
    val startReopens = mutableListOf<Boolean>()

    /** Whether each start was only allowed to resume, in order. */
    val startResumeOnlys = mutableListOf<Boolean>()

    /** The answer text as the ViewModel sent it, in order — what the autosave assertions read. */
    val savedTexts = mutableListOf<String>()

    /** The files as the ViewModel sent them, in order. */
    val addedFiles = mutableListOf<UploadFile>()

    /** What each save of the classwork order sent, in order. */
    val reorders = mutableListOf<List<ReorderClassworkEntry>>()

    /** Each quiz autosave payload with the flag set that rode along with it. */
    val savedQuizAnswers = mutableListOf<Pair<Map<String, AnswerResponse>, Set<String>>>()

    private fun <T> stream(name: String, answer: () -> Resource<T>): Flow<Resource<T>> = flow {
        calls += name
        emit(Resource.Loading())
        inFlight?.await()
        emit(answer())
    }

    override fun getCourses(): Flow<Resource<List<Course>>> = stream("getCourses", coursesAnswer)

    override fun getCourseDetail(courseId: String): Flow<Resource<CourseDetail>> =
        stream("getCourseDetail", courseDetailAnswer)

    override fun getCourseMaterials(courseId: String): Flow<Resource<List<Material>>> =
        stream("getCourseMaterials", materialsAnswer)

    override fun getCourseTopics(courseId: String): Flow<Resource<List<Topic>>> =
        stream("getCourseTopics", topicsAnswer)

    override fun reorderClasswork(courseId: String, items: List<ReorderClassworkEntry>): Flow<Resource<Unit>> = flow {
        reorders += items
        emitAll(stream("reorderClasswork") { reorderAnswer(items) })
    }

    override fun getMaterialDetail(courseId: String, materialId: String): Flow<Resource<MaterialDetail>> =
        stream("getMaterialDetail", materialDetailAnswer)

    override fun markMaterialComplete(materialId: String): Flow<Resource<Unit>> =
        stream("markMaterialComplete", markCompleteAnswer)

    override fun getCourseAssignments(courseId: String): Flow<Resource<List<Assignment>>> =
        stream("getCourseAssignments", assignmentsAnswer)

    override fun getAssignmentDetail(assignmentId: String): Flow<Resource<AssignmentDetail>> =
        stream("getAssignmentDetail", assignmentDetailAnswer)

    override suspend fun createSubmissionDraft(assignmentId: String): Resource<Submission> {
        calls += "createSubmissionDraft"
        writeGate?.await()
        return createDraftAnswer()
    }

    override suspend fun saveSubmissionText(submissionId: String, textHtml: String): Resource<Submission> {
        calls += "saveSubmissionText"
        savedTexts += textHtml
        writeGate?.await()
        return saveTextAnswer(textHtml)
    }

    override suspend fun addSubmissionFile(submissionId: String, file: UploadFile): Resource<LmsAttachment> {
        calls += "addSubmissionFile"
        addedFiles += file
        writeGate?.await()
        return addFileAnswer()
    }

    override suspend fun addSubmissionLink(submissionId: String, linkUrl: String): Resource<LmsAttachment> {
        calls += "addSubmissionLink:$linkUrl"
        writeGate?.await()
        return addLinkAnswer()
    }

    override suspend fun removeSubmissionAttachment(attachmentId: String): Resource<Unit> {
        calls += "removeSubmissionAttachment:$attachmentId"
        writeGate?.await()
        return removeAttachmentAnswer()
    }

    override suspend fun submitSubmission(submissionId: String): Resource<Submission> {
        calls += "submitSubmission"
        writeGate?.await()
        return submitAnswer()
    }

    override suspend fun unsubmitSubmission(submissionId: String): Resource<Submission> {
        calls += "unsubmitSubmission"
        writeGate?.await()
        return unsubmitAnswer()
    }

    override fun getCourseQuizzes(courseId: String): Flow<Resource<List<Quiz>>> =
        stream("getCourseQuizzes", quizzesAnswer)

    override fun getQuizDetail(quizId: String): Flow<Resource<Quiz>> = stream("getQuizDetail", quizDetailAnswer)

    override fun getQuizAttempts(quizId: String): Flow<Resource<List<QuizAttemptSummary>>> =
        stream("getQuizAttempts", quizAttemptsAnswer)

    override fun startOrResumeQuizAttempt(
        quizId: String,
        passcode: String?,
        reopenLast: Boolean,
        resumeOnly: Boolean,
    ): Flow<Resource<QuizAttemptDetail>> {
        startPasscodes += passcode
        startReopens += reopenLast
        startResumeOnlys += resumeOnly
        return stream("startOrResumeQuizAttempt", startAttemptAnswer)
    }

    override fun getQuizAttempt(attemptId: String): Flow<Resource<QuizAttemptDetail>> =
        stream("getQuizAttempt:$attemptId", getAttemptAnswer)

    override suspend fun saveQuizAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
        singleDevice: Boolean,
    ): Resource<Set<String>> {
        calls += "saveQuizAnswers"
        singleDeviceFlags += singleDevice
        savedQuizAnswers += answers to flagged
        writeGate?.await()
        return saveQuizAnswersAnswer()
    }

    override fun submitQuizAttempt(attemptId: String, singleDevice: Boolean): Flow<Resource<QuizAttemptDetail>> {
        singleDeviceFlags += singleDevice
        return stream("submitQuizAttempt", submitQuizAnswer)
    }

    override suspend fun reportQuizLocation(attemptId: String, latitude: Double, longitude: Double): Resource<Unit> {
        calls += "reportQuizLocation:$attemptId:$latitude,$longitude"
        return locationReportAnswer()
    }

    override suspend fun reportQuizAppSwitch(
        attemptId: String,
        reportId: String,
    ): Resource<AppSwitchResult> {
        calls += "reportQuizAppSwitch:$attemptId"
        appSwitchReportIds += reportId
        writeGate?.await()
        return appSwitchAnswer()
    }
}
