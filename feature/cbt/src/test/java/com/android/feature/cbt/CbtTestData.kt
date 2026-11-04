package com.android.feature.cbt

import android.os.SystemClock
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.QuestionBlankDto
import com.android.core.question.data.dto.QuestionContentDto
import com.android.core.question.data.dto.QuestionDto
import com.android.core.question.data.dto.QuestionOptionDto
import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.android.feature.cbt.data.remote.dto.ExamAnswerDto
import com.android.feature.cbt.data.remote.dto.ExamAppSwitchResultDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDetailDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptSummaryDto
import com.android.feature.cbt.data.remote.dto.ExamDetailDto
import com.android.feature.cbt.data.remote.dto.ExamIntegrityViolationResultDto
import com.android.feature.cbt.data.remote.dto.ExamMeItemDto
import com.android.feature.cbt.data.remote.dto.ExamMicrophoneStateDto
import com.android.feature.cbt.data.remote.dto.ExamOwnerDto
import com.android.feature.cbt.data.remote.dto.ExamSubjectDto
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.model.ExamAttemptSummary
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegrityViolationResult
import com.android.feature.cbt.domain.repository.CbtRepository
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.GetMicrophoneStateUseCase
import com.android.feature.cbt.domain.usecase.ReportAppSwitchUseCase
import com.android.feature.cbt.domain.usecase.ReportExamLocationUseCase
import com.android.feature.cbt.domain.usecase.ReportIntegrityViolationUseCase
import com.android.feature.cbt.domain.usecase.SaveExamAnswersUseCase
import com.android.feature.cbt.domain.usecase.SubmitExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.UploadAudioChunkUseCase
import com.android.feature.cbt.domain.usecase.UploadCameraFrameUseCase
import com.android.feature.cbt.ui.examrunner.ExamRunnerViewModel
import com.android.feature.cbt.util.DeviceIntegrityChecker
import com.android.feature.cbt.util.ExamLocation
import com.android.feature.cbt.util.LocationService
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import java.io.IOException
import java.time.LocalDateTime
import java.util.TimeZone

// ---- wire fixtures -----------------------------------------------------------------------------

/**
 * The error envelope shape every CBT mapper reads, matching the `body(code)` helper the two
 * existing `CbtErrors` tests already use. [field] is `_root` for a guard failure that belongs to
 * the request as a whole rather than to one input.
 */
fun errorBody(code: String, field: String = "_root", message: String = "Pengerjaan tidak ditemukan") = """
    {
      "success": false,
      "message": "Not Found",
      "errors": [
        { "code": "$code", "field": "$field", "message": "$message" }
      ],
      "result": null
    }
""".trimIndent()

/**
 * A start refused with [code], built by the same mapper the repository uses, so a ViewModel test sees
 * the stamped message and the code exactly as they arrive from a real response.
 */
fun startRefusal(code: String, httpStatus: Int = 400): Resource.Error<ExamAttemptStart> =
    CbtErrors.attemptStartError(httpStatus, errorBody(code))

/**
 * A 404 with nothing in it to read — the shape AND-133 is about. The server never sends this; a
 * route missing from the deployment, a proxy's own error page or a truncated response does, and on
 * a fire-and-forget proctoring call it must not end a live exam.
 */
const val BARE_404_BODY = ""

/** A 404 whose body is not the envelope at all — an HTML error page from a proxy. */
const val UNPARSEABLE_404_BODY = "<html><body>404 Not Found</body></html>"

/** A 404 carrying a well-formed envelope that simply names no `errors[]`. */
val EMPTY_ERRORS_404_BODY = """
    { "success": false, "message": "Not Found", "errors": [], "result": null }
""".trimIndent()

fun examMeItemDto(
    id: String? = "exam-1",
    title: String? = "Ulangan Harian Matematika",
    subject: ExamSubjectDto? = ExamSubjectDto(id = "subject-1", name = "Matematika"),
    owner: ExamOwnerDto? = ExamOwnerDto(id = "teacher-1", name = "Sri Wahyuni"),
    displayStatus: String? = "ONGOING",
    isScheduled: Boolean? = true,
    openAt: String? = "2026-07-21T08:00:00+08:00",
    dueAt: String? = "2026-07-21T10:00:00+08:00",
    durationMinutes: Int? = 120,
    questionCount: Int? = 10,
    showResults: Boolean? = true,
    attempt: ExamAttemptSummaryDto? = null,
) = ExamMeItemDto(
    id = id,
    title = title,
    subject = subject,
    owner = owner,
    displayStatus = displayStatus,
    isScheduled = isScheduled,
    openAt = openAt,
    dueAt = dueAt,
    durationMinutes = durationMinutes,
    questionCount = questionCount,
    showResults = showResults,
    attempt = attempt,
)

fun examAttemptSummaryDto(
    id: String? = "attempt-1",
    status: String? = "IN_PROGRESS",
    submittedAt: String? = null,
    totalScore: Int? = null,
) = ExamAttemptSummaryDto(id = id, status = status, submittedAt = submittedAt, totalScore = totalScore)

fun examDetailDto(
    id: String? = "exam-1",
    title: String? = "Ulangan Harian Matematika",
    subject: ExamSubjectDto? = ExamSubjectDto(id = "subject-1", name = "Matematika"),
    owner: ExamOwnerDto? = ExamOwnerDto(id = "teacher-1", name = "Sri Wahyuni"),
    displayStatus: String? = "ONGOING",
    description: String? = "Kerjakan dengan jujur.",
    isScheduled: Boolean? = true,
    openAt: String? = "2026-07-21T08:00:00+08:00",
    dueAt: String? = "2026-07-21T10:00:00+08:00",
    durationMinutes: Int? = 120,
    questionCount: Int? = 10,
    questionLimit: Int? = null,
    passingScore: Int? = 75,
    showResults: Boolean? = true,
    showPoints: Boolean? = true,
    requiresPasscode: Boolean? = false,
    cameraMode: String? = "OFF",
    requireLocation: Boolean? = false,
    enforceIntegrity: Boolean? = false,
    appSwitchLimit: Int? = 3,
) = ExamDetailDto(
    id = id,
    title = title,
    subject = subject,
    owner = owner,
    displayStatus = displayStatus,
    description = description,
    isScheduled = isScheduled,
    openAt = openAt,
    dueAt = dueAt,
    durationMinutes = durationMinutes,
    questionCount = questionCount,
    questionLimit = questionLimit,
    passingScore = passingScore,
    showResults = showResults,
    showPoints = showPoints,
    requiresPasscode = requiresPasscode,
    cameraMode = cameraMode,
    requireLocation = requireLocation,
    enforceIntegrity = enforceIntegrity,
    appSwitchLimit = appSwitchLimit,
)

fun examAttemptDto(
    id: String? = "attempt-1",
    examId: String? = "exam-1",
    status: String? = "IN_PROGRESS",
    startedAt: String? = "2026-07-21T08:00:00+08:00",
    deadline: String? = "2026-07-21T10:00:00+08:00",
) = ExamAttemptDto(id = id, examId = examId, status = status, startedAt = startedAt, deadline = deadline)

fun questionDto(
    id: String? = "q-1",
    order: Int? = 1,
    type: String? = "MULTIPLE_CHOICE",
    text: String? = "Berapa hasil 2 + 2?",
    content: QuestionContentDto? = QuestionContentDto(
        options = listOf(
            QuestionOptionDto(id = "opt-a", text = "3"),
            QuestionOptionDto(id = "opt-b", text = "4"),
        ),
    ),
    points: Int? = 10,
) = QuestionDto(id = id, order = order, type = type, text = text, content = content, points = points)

fun orderingQuestionDto(
    id: String = "q-order",
    items: List<String> = listOf("item-1", "item-2", "item-3"),
) = questionDto(
    id = id,
    order = 2,
    type = "ORDERING",
    text = "Urutkan langkah berikut.",
    content = QuestionContentDto(items = items.map { QuestionOptionDto(id = it, text = it) }),
)

fun fillBlankQuestionDto(id: String = "q-blank", blanks: List<String> = listOf("b-1")) = questionDto(
    id = id,
    order = 3,
    type = "FILL_BLANK",
    text = "Ibu kota Indonesia adalah ___.",
    content = QuestionContentDto(blanks = blanks.map { QuestionBlankDto(id = it) }),
)

fun examAnswerDto(
    examQuestionId: String? = "q-1",
    response: AnswerResponseDto? = AnswerResponseDto(selected = com.google.gson.JsonPrimitive("opt-b")),
    isCorrect: Boolean? = null,
    earnedPoints: Int? = null,
    feedback: String? = null,
) = ExamAnswerDto(
    examQuestionId = examQuestionId,
    response = response,
    isCorrect = isCorrect,
    earnedPoints = earnedPoints,
    feedback = feedback,
)

fun examAttemptDetailDto(
    id: String? = "attempt-1",
    examId: String? = "exam-1",
    status: String? = "IN_PROGRESS",
    deadline: String? = "2026-07-21T10:00:00+08:00",
    questions: List<QuestionDto>? = listOf(questionDto()),
    answers: List<ExamAnswerDto>? = null,
    appSwitchCount: Int? = 0,
    totalScore: Int? = null,
) = ExamAttemptDetailDto(
    id = id,
    examId = examId,
    status = status,
    deadline = deadline,
    questions = questions,
    answers = answers,
    appSwitchCount = appSwitchCount,
    totalScore = totalScore,
)

fun microphoneStateDto(unmuted: Boolean? = true) = ExamMicrophoneStateDto(unmuted = unmuted)

fun appSwitchResultDto(
    appSwitchCount: Int? = 1,
    remainingWarnings: Int? = 2,
    locked: Boolean? = false,
) = ExamAppSwitchResultDto(
    appSwitchCount = appSwitchCount,
    remainingWarnings = remainingWarnings,
    locked = locked,
)

fun integrityViolationResultDto(recorded: Boolean? = true, violationCount: Int? = 1) =
    ExamIntegrityViolationResultDto(recorded = recorded, violationCount = violationCount)

// ---- domain fixtures ---------------------------------------------------------------------------

fun question(
    id: String = "q-1",
    order: Int = 1,
    type: QuestionType = QuestionType.MULTIPLE_CHOICE,
    text: String = "Berapa hasil 2 + 2?",
    options: List<QuestionOption> = listOf(QuestionOption("opt-a", "3"), QuestionOption("opt-b", "4")),
    orderingItems: List<QuestionOption> = emptyList(),
    matchingLeft: List<QuestionOption> = emptyList(),
    matchingRight: List<QuestionOption> = emptyList(),
    blankIds: List<String> = emptyList(),
    points: Int? = 10,
) = Question(
    id = id,
    order = order,
    type = type,
    text = text,
    options = options,
    matchingLeft = matchingLeft,
    matchingRight = matchingRight,
    orderingItems = orderingItems,
    blankIds = blankIds,
    points = points,
)

fun orderingQuestion(id: String = "q-order", items: List<String> = listOf("item-1", "item-2")) = question(
    id = id,
    order = 2,
    type = QuestionType.ORDERING,
    text = "Urutkan langkah berikut.",
    options = emptyList(),
    orderingItems = items.map { QuestionOption(it, it) },
)

fun examAttemptSummary(
    id: String = "attempt-1",
    status: ExamAttemptStatus = ExamAttemptStatus.IN_PROGRESS,
    submittedAt: LocalDateTime? = null,
    totalScore: Int? = null,
) = ExamAttemptSummary(id = id, status = status, submittedAt = submittedAt, totalScore = totalScore)

fun exam(
    id: String = "exam-1",
    title: String = "Ulangan Harian Matematika",
    subjectName: String = "Matematika",
    ownerName: String = "Sri Wahyuni",
    displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
    isScheduled: Boolean = true,
    openAt: LocalDateTime? = LocalDateTime.of(2026, 7, 21, 8, 0),
    dueAt: LocalDateTime? = LocalDateTime.of(2026, 7, 21, 10, 0),
    durationMinutes: Int? = 120,
    questionCount: Int = 10,
    showResults: Boolean = true,
    attempt: ExamAttemptSummary? = null,
) = Exam(
    id = id,
    title = title,
    subjectName = subjectName,
    ownerName = ownerName,
    displayStatus = displayStatus,
    isScheduled = isScheduled,
    openAt = openAt,
    dueAt = dueAt,
    durationMinutes = durationMinutes,
    questionCount = questionCount,
    showResults = showResults,
    attempt = attempt,
)

fun examDetail(
    id: String = "exam-1",
    title: String = "Ulangan Harian Matematika",
    displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
    requiresPasscode: Boolean = false,
    cameraMode: ExamCameraMode = ExamCameraMode.OFF,
    requireLocation: Boolean = false,
    enforceIntegrity: Boolean = false,
    appSwitchLimit: Int = 3,
    showResults: Boolean = true,
    showPoints: Boolean = true,
    passingScore: Int? = 75,
) = ExamDetail(
    id = id,
    title = title,
    subjectName = "Matematika",
    ownerName = "Sri Wahyuni",
    displayStatus = displayStatus,
    description = "Kerjakan dengan jujur.",
    isScheduled = true,
    openAt = LocalDateTime.of(2026, 7, 21, 8, 0),
    dueAt = LocalDateTime.of(2026, 7, 21, 10, 0),
    durationMinutes = 120,
    questionCount = 10,
    questionLimit = null,
    passingScore = passingScore,
    showResults = showResults,
    showPoints = showPoints,
    requiresPasscode = requiresPasscode,
    cameraMode = cameraMode,
    requireLocation = requireLocation,
    enforceIntegrity = enforceIntegrity,
    appSwitchLimit = appSwitchLimit,
)

fun attemptStart(
    attemptId: String = "attempt-1",
    examId: String = "exam-1",
    status: ExamAttemptStatus = ExamAttemptStatus.IN_PROGRESS,
    deadline: LocalDateTime? = null,
) = ExamAttemptStart(
    attemptId = attemptId,
    examId = examId,
    status = status,
    startedAt = LocalDateTime.of(2026, 7, 21, 8, 0),
    deadline = deadline,
)

/**
 * A loaded attempt. [deadline] defaults to null — an unscheduled attempt starts no countdown, which
 * is what keeps a ViewModel test from waiting on a wall clock the test scheduler cannot move.
 */
fun examAttemptDetail(
    attemptId: String = "attempt-1",
    examId: String = "exam-1",
    status: ExamAttemptStatus = ExamAttemptStatus.IN_PROGRESS,
    deadline: LocalDateTime? = null,
    questions: List<Question> = listOf(question()),
    answers: Map<String, AnswerResponse> = emptyMap(),
    answerGrading: Map<String, AnswerGrading> = emptyMap(),
    totalScore: Int? = null,
    appSwitchCount: Int = 0,
) = ExamAttemptDetail(
    attemptId = attemptId,
    examId = examId,
    status = status,
    deadline = deadline,
    questions = questions,
    answers = answers,
    answerGrading = answerGrading,
    totalScore = totalScore,
    appSwitchCount = appSwitchCount,
)

fun appSwitchResult(appSwitchCount: Int = 1, remainingWarnings: Int = 2, locked: Boolean = false) =
    ExamAppSwitchResult(appSwitchCount, remainingWarnings, locked)

fun submitResult(
    attemptId: String = "attempt-1",
    status: ExamAttemptStatus = ExamAttemptStatus.SUBMITTED,
) = ExamAttemptSubmitResult(attemptId = attemptId, status = status)

// ---- the repository fake -----------------------------------------------------------------------

/**
 * Records every call and answers from settable lambdas, per the `FakeJadwalRepository` precedent —
 * a test states what came back and then asserts what was asked for.
 *
 * The answers that matter for a runner test are indexed (1-based): a submit refused once and
 * accepted on the retry, or an autosave that fails only its second cycle, is the difference between
 * pinning a guard and pinning a happy path. The `inFlight` gates hold a call after it was made but
 * before it answers, which is what makes "changed mid-flight" a state a test can actually be in.
 */
class FakeCbtRepository : CbtRepository {

    val myExamsCalls = mutableListOf<Boolean>()
    var myExamsAnswer: () -> Resource<List<Exam>> = { Resource.Success(emptyList()) }
    var myExamsInFlight: CompletableDeferred<Unit>? = null

    val examDetailCalls = mutableListOf<String>()
    var examDetailAnswer: () -> Resource<ExamDetail> = { Resource.Success(examDetail()) }
    var examDetailInFlight: CompletableDeferred<Unit>? = null

    /** Everything one `startExamAttempt` was asked to send, so a test can pin the payload. */
    data class StartCall(
        val examId: String,
        val passcode: String?,
        val deviceId: String,
        val latitude: Double?,
        val longitude: Double?,
        val integrityToken: String?,
        val integritySignals: List<String>?,
    )

    val startCalls = mutableListOf<StartCall>()
    var startAnswer: (Int) -> Resource<ExamAttemptStart> = { Resource.Success(attemptStart()) }

    val attemptCalls = mutableListOf<String>()
    var attemptAnswer: (Int) -> Resource<ExamAttemptDetail> = { Resource.Success(examAttemptDetail()) }
    var attemptInFlight: CompletableDeferred<Unit>? = null

    val saveCalls = mutableListOf<Map<String, AnswerResponse>>()
    var saveAnswer: (Int) -> Resource<Unit> = { Resource.Success(Unit) }
    var saveInFlight: CompletableDeferred<Unit>? = null

    val submitCalls = mutableListOf<String>()
    var submitInFlight: CompletableDeferred<Unit>? = null
    var submitAnswer: (Int) -> Resource<ExamAttemptSubmitResult> = { Resource.Success(submitResult()) }

    val appSwitchCalls = mutableListOf<String>()
    val appSwitchReportIds = mutableListOf<String>()
    var appSwitchInFlight: CompletableDeferred<Unit>? = null
    var appSwitchAnswer: (Int) -> Resource<ExamAppSwitchResult> = { Resource.Success(appSwitchResult()) }

    val cameraFrameCalls = mutableListOf<ByteArray>()
    var cameraFrameAnswer: (Int) -> Resource<Unit> = { Resource.Success(Unit) }

    val micStateCalls = mutableListOf<String>()
    var micStateAnswer: (Int) -> Resource<Boolean> = { Resource.Success(false) }

    val audioChunkCalls = mutableListOf<ByteArray>()
    var audioChunkAnswer: (Int) -> Resource<Unit> = { Resource.Success(Unit) }

    /** One entry per report, holding the coordinate it carried. */
    val locationReportCalls = mutableListOf<Pair<Double, Double>>()
    var locationReportAnswer: (Int) -> Resource<Unit> = { Resource.Success(Unit) }

    /** One entry per report, holding the `reason` and `detail` it carried. */
    val integrityViolationCalls = mutableListOf<Pair<String, String?>>()
    var integrityViolationAnswer: (Int) -> Resource<ExamIntegrityViolationResult> =
        { Resource.Success(ExamIntegrityViolationResult(recorded = true, violationCount = 1)) }

    override suspend fun getMyExams(forceRefresh: Boolean): Resource<List<Exam>> {
        myExamsCalls += forceRefresh
        myExamsInFlight?.await()
        return myExamsAnswer()
    }

    override suspend fun getExamDetail(examId: String): Resource<ExamDetail> {
        examDetailCalls += examId
        examDetailInFlight?.await()
        return examDetailAnswer()
    }

    override suspend fun startExamAttempt(
        examId: String,
        passcode: String?,
        deviceId: String,
        latitude: Double?,
        longitude: Double?,
        integrityToken: String?,
        integritySignals: List<String>?,
    ): Resource<ExamAttemptStart> {
        startCalls += StartCall(examId, passcode, deviceId, latitude, longitude, integrityToken, integritySignals)
        return startAnswer(startCalls.size)
    }

    override suspend fun getExamAttempt(attemptId: String): Resource<ExamAttemptDetail> {
        attemptCalls += attemptId
        attemptInFlight?.await()
        return attemptAnswer(attemptCalls.size)
    }

    override suspend fun saveExamAnswers(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
    ): Resource<Unit> {
        saveCalls += answers
        saveInFlight?.await()
        return saveAnswer(saveCalls.size)
    }

    override suspend fun submitExamAttempt(attemptId: String): Resource<ExamAttemptSubmitResult> {
        submitCalls += attemptId
        submitInFlight?.await()
        return submitAnswer(submitCalls.size)
    }

    override suspend fun reportAppSwitch(attemptId: String, reportId: String): Resource<ExamAppSwitchResult> {
        appSwitchCalls += attemptId
        appSwitchReportIds += reportId
        appSwitchInFlight?.await()
        return appSwitchAnswer(appSwitchCalls.size)
    }

    override suspend fun uploadCameraFrame(attemptId: String, jpegBytes: ByteArray): Resource<Unit> {
        cameraFrameCalls += jpegBytes
        return cameraFrameAnswer(cameraFrameCalls.size)
    }

    override suspend fun getMicrophoneState(attemptId: String): Resource<Boolean> {
        micStateCalls += attemptId
        return micStateAnswer(micStateCalls.size)
    }

    override suspend fun uploadAudioChunk(attemptId: String, webmBytes: ByteArray): Resource<Unit> {
        audioChunkCalls += webmBytes
        return audioChunkAnswer(audioChunkCalls.size)
    }

    override suspend fun reportExamLocation(
        attemptId: String,
        latitude: Double,
        longitude: Double,
    ): Resource<Unit> {
        locationReportCalls += latitude to longitude
        return locationReportAnswer(locationReportCalls.size)
    }

    override suspend fun reportIntegrityViolation(
        attemptId: String,
        reason: String,
        detail: String?,
    ): Resource<ExamIntegrityViolationResult> {
        integrityViolationCalls += reason to detail
        return integrityViolationAnswer(integrityViolationCalls.size)
    }
}

// ---- the runner harness ------------------------------------------------------------------------

/**
 * Assembles [ExamRunnerViewModel]'s twelve collaborators over one [FakeCbtRepository].
 *
 * The two framework-bound ones are mocked rather than faked: `DeviceIntegrityChecker` reads half a
 * dozen system services through a `callbackFlow` over a `Looper`, and `LocationService` is the fused
 * location provider. What the runner does with what they report is the part a JVM test can reach,
 * so a mock returning [integritySignals]/[locationAnswer] is exactly the seam that matters.
 */
class ExamRunnerHarness(val repository: FakeCbtRepository = FakeCbtRepository()) {

    val locationService = mockk<LocationService>()
    val integrityChecker = mockk<DeviceIntegrityChecker>()

    /**
     * What the device monitor reports. Replayed, so a test may state the findings before the
     * ViewModel is built — monitoring only starts once *both* the attempt and the exam settings
     * have landed, and a non-replaying flow would emit into nobody.
     */
    val integritySignals = MutableSharedFlow<List<ExamIntegrityFinding>>(replay = 1, extraBufferCapacity = 8)

    /** The fix the runner's periodic report picks up. Null (the default) reports nothing at all. */
    var locationAnswer: () -> ExamLocation? = { null }

    /** What `SystemClock.elapsedRealtime()` answers — the app-switch coalescing window's only input. */
    var elapsedRealtimeMs = 10_000L

    val serverClock = ServerClock(elapsedRealtime = { elapsedRealtimeMs })

    /** Every ViewModel this harness has built, so [runnerTest] can shut their scopes down. */
    val built = mutableListOf<ExamRunnerViewModel>()

    init {
        silenceAndroidLog()
        mockkStatic(SystemClock::class)
        every { SystemClock.elapsedRealtime() } answers { elapsedRealtimeMs }
        every { integrityChecker.observe() } returns integritySignals
        coEvery { locationService.getCurrentLocation(any()) } answers { locationAnswer() }
    }

    fun build(): ExamRunnerViewModel = ExamRunnerViewModel(
        getExamAttempt = GetExamAttemptUseCase(repository),
        getExamDetail = GetExamDetailUseCase(repository),
        saveExamAnswers = SaveExamAnswersUseCase(repository),
        submitExamAttempt = SubmitExamAttemptUseCase(repository),
        reportAppSwitch = ReportAppSwitchUseCase(repository),
        uploadCameraFrame = UploadCameraFrameUseCase(repository),
        getMicrophoneState = GetMicrophoneStateUseCase(repository),
        uploadAudioChunk = UploadAudioChunkUseCase(repository),
        reportExamLocation = ReportExamLocationUseCase(repository),
        locationService = locationService,
        reportIntegrityViolation = ReportIntegrityViolationUseCase(repository),
        integrityChecker = integrityChecker,
        serverClock = serverClock,
    ).also { built += it }

    /** Builds the ViewModel and starts it on the exam/attempt the fixtures default to. */
    fun started(examId: String = "exam-1", attemptId: String = "attempt-1"): ExamRunnerViewModel =
        build().also { it.start(examId, attemptId) }
}

// ---- scheduler plumbing ------------------------------------------------------------------------

/**
 * Collects everything a `Channel`-backed effect flow emits from now on.
 *
 * The collector has to be running *before* the intent is called and it has to be unconfined, or the
 * emission and the assertion never meet. `ExamListViewModel`'s channel makes that mandatory rather
 * than merely tidy: it is a plain `Channel()` — rendezvous, unlike every other CBT ViewModel's
 * `Channel.BUFFERED` — so a `trySend` with no receiver already suspended on it is simply dropped,
 * and an effect assertion written the other way round would pass on nothing at all.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/**
 * `runTest`, plus the one piece of cleanup [ExamRunnerViewModel] makes mandatory.
 *
 * A successfully loaded IN_PROGRESS attempt starts a 5-second mic poll and a 5-minute location
 * report, both `while (isActive)` in `viewModelScope`, which is not a child of the test's scope.
 * `runTest` ends by draining the scheduler until it is idle — something a loop that reschedules
 * itself never allows — so the test would spin forever *after* its last assertion has already
 * passed, and report nothing at all. Cancelling the scope is what a cleared ViewModel does anyway.
 */
fun ExamRunnerHarness.runnerTest(body: suspend TestScope.() -> Unit) = runTest {
    try {
        body()
    } finally {
        built.forEach { it.viewModelScope.cancel() }
    }
}

/**
 * Hands the scheduler whatever is ready to run right now, and never `advanceUntilIdle()` — same
 * loops as above, seen from inside a test: the scheduler never runs out of work.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.settle() {
    testScheduler.runCurrent()
}

/**
 * Moves virtual time forward by [millis] and then runs whatever landed exactly on the new instant —
 * `advanceTimeBy` alone runs only what was scheduled strictly before it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.settleAfter(millis: Long) {
    testScheduler.advanceTimeBy(millis)
    testScheduler.runCurrent()
}

/**
 * `android.util.Log` is a throwing stub on the JVM classpath — `:feature:cbt` does not set
 * `unitTests.isReturnDefaultValues` — and the runner logs on every swallowed failure, so an
 * unstubbed diagnostic fails the test somewhere other than at its assertion.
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
 * The zone every date assertion in this module is written against.
 *
 * `ExamMappers.parseDateTime` converts an offset/`Z` value through `ZoneId.systemDefault()`, so a
 * test that does not pin the zone asserts on whatever machine happens to run it — green in
 * Samarinda, red on a UTC build agent. WITA is the school's own zone and the one the fixtures'
 * `+08:00` stamps are written in.
 */
const val SCHOOL_ZONE = "Asia/Makassar"

/** Pins [SCHOOL_ZONE] and hands back the zone that was in force, for the matching restore. */
fun pinSchoolTimeZone(): TimeZone {
    val previous = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone(SCHOOL_ZONE))
    return previous
}

/**
 * A `DataStore<Preferences>` held in memory, with the two disk failures DataStore surfaces as
 * `IOException`: a file it cannot read (corrupt) and one it cannot write (a full disk).
 */
class FakePreferencesStore(
    var failReads: Boolean = false,
    var failWrites: Boolean = false,
) : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())

    var writes = 0
        private set

    override val data: Flow<Preferences> = flow {
        if (failReads) throw IOException("Unable to read the preferences file")
        // Taken before the suspension, so two first starts can both read the file without an id.
        val snapshot = state.value
        yield()
        emit(snapshot)
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        if (failWrites) throw IOException("No space left on device")
        writes++
        return transform(state.value).also { state.value = it }
    }
}
