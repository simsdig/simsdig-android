package com.android.feature.cbt.ui

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamAttemptSummary
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.ui.examdetail.ExamDetailContent
import com.android.feature.cbt.ui.examdetail.ExamDetailUiState
import com.android.feature.cbt.ui.examlist.ExamListContent
import com.android.feature.cbt.ui.examlist.ExamListUiState
import com.android.feature.cbt.ui.examresult.ExamResultContent
import com.android.feature.cbt.ui.examresult.ExamResultUiState
import com.android.feature.cbt.ui.examrunner.ExamLockTier
import com.android.feature.cbt.ui.examrunner.ExamRunnerContent
import com.android.feature.cbt.ui.examrunner.ExamRunnerUiState
import com.android.feature.cbt.ui.examstart.ExamStartContent
import com.android.feature.cbt.ui.examstart.ExamStartUiState
import java.time.LocalDateTime

/*
 * The five CBT screens at phone width and at both tablet widths (SG-36).
 *
 * They exist because this module cannot be verified any other way before a device pass: there is no
 * tablet attached, the runner is the one screen a student cannot back out of and retry, and the
 * expanded previews are where the two-pane split — question on the left, navigator permanently on
 * the right — is actually visible. The compact preview of each is the control: it must look exactly
 * as the screen does on a phone today.
 *
 * Fixtures live here rather than in CbtTestData, which is in src/test and so is not on this source
 * set's classpath.
 */

private val NOW: LocalDateTime = LocalDateTime.of(2026, 9, 5, 8, 0)

private fun previewExam(
    id: String,
    title: String,
    subjectName: String,
    displayStatus: ExamDisplayStatus,
    openAt: LocalDateTime?,
    dueAt: LocalDateTime?,
    attempt: ExamAttemptSummary? = null,
) = Exam(
    id = id,
    title = title,
    subjectName = subjectName,
    ownerName = "Bu Rahmawati",
    displayStatus = displayStatus,
    isScheduled = openAt != null,
    openAt = openAt,
    dueAt = dueAt,
    durationMinutes = 90,
    questionCount = 40,
    showResults = true,
    attempt = attempt,
)

private val previewExams = listOf(
    previewExam(
        id = "e1",
        title = "Penilaian Tengah Semester — Matematika Wajib",
        subjectName = "Matematika",
        displayStatus = ExamDisplayStatus.ONGOING,
        openAt = NOW.minusMinutes(30),
        dueAt = NOW.plusMinutes(45),
    ),
    previewExam(
        id = "e2",
        title = "Ulangan Harian Teks Eksposisi",
        subjectName = "Bahasa Indonesia",
        displayStatus = ExamDisplayStatus.SCHEDULED,
        openAt = NOW.plusHours(3),
        dueAt = NOW.plusHours(5),
    ),
    previewExam(
        id = "e3",
        title = "Kuis Hukum Newton",
        subjectName = "Fisika",
        displayStatus = ExamDisplayStatus.FINISHED,
        openAt = NOW.minusDays(2),
        dueAt = NOW.minusDays(2).plusHours(1),
        attempt = ExamAttemptSummary(
            id = "a3",
            status = ExamAttemptStatus.GRADED,
            submittedAt = NOW.minusDays(2).plusMinutes(50),
            totalScore = 88,
        ),
    ),
)

private val previewExamDetail = ExamDetail(
    id = "e1",
    title = "Penilaian Tengah Semester — Matematika Wajib",
    subjectName = "Matematika",
    ownerName = "Bu Rahmawati",
    displayStatus = ExamDisplayStatus.ONGOING,
    description = "<p>Kerjakan seluruh soal secara mandiri. Alat hitung tidak diperbolehkan " +
        "kecuali diinstruksikan oleh pengawas ruangan.</p>",
    isScheduled = true,
    openAt = NOW.minusMinutes(30),
    dueAt = NOW.plusMinutes(45),
    durationMinutes = 90,
    questionCount = 60,
    questionLimit = 40,
    passingScore = 75,
    showResults = true,
    showPoints = true,
    requiresPasscode = true,
    cameraMode = ExamCameraMode.MANDATORY,
    // Left off on purpose: the location row reads the device's own location toggle, which a
    // @Preview has no meaningful answer for. Everything else on the supervision card still renders.
    requireLocation = false,
    enforceIntegrity = true,
    appSwitchLimit = 3,
)

/** Twenty questions, so the navigator grid is the size it is in a real paper. */
private val previewQuestions: List<Question> = List(20) { index ->
    Question(
        id = "q$index",
        order = index + 1,
        type = if (index % 4 == 3) QuestionType.ESSAY else QuestionType.MULTIPLE_CHOICE,
        text = if (index % 4 == 3) {
            "Jelaskan langkah-langkah menentukan persamaan garis yang melalui dua titik."
        } else {
            "Tentukan nilai <i>x</i> yang memenuhi persamaan 3<i>x</i> + ${index + 2} = ${3 * index + 11}."
        },
        options = if (index % 4 == 3) {
            emptyList()
        } else {
            listOf(
                QuestionOption(id = "q$index-a", text = "${index + 1}"),
                QuestionOption(id = "q$index-b", text = "${index + 3}"),
                QuestionOption(id = "q$index-c", text = "${index + 5}"),
                QuestionOption(id = "q$index-d", text = "${index + 7}"),
            )
        },
        points = 5,
    )
}

/** The first nine answered, which is what makes the navigator's three chip states all visible. */
private val previewAnswers: Map<String, AnswerResponse> = previewQuestions
    .take(9)
    .associate { question ->
        question.id to if (question.type == QuestionType.ESSAY) {
            AnswerResponse.Essay("Gunakan rumus gradien dua titik, lalu substitusikan salah satu titik.")
        } else {
            AnswerResponse.SingleChoice("${question.id}-b")
        }
    }

private fun previewRunnerState(
    currentIndex: Int = 4,
    lockTier: ExamLockTier = ExamLockTier.PINNED,
    isAppSwitchLocked: Boolean = false,
    appSwitchCount: Int = 1,
    isSaving: Boolean = false,
) = ExamRunnerUiState(
    isLoading = false,
    examId = "e1",
    attemptId = "a1",
    questions = previewQuestions,
    answers = previewAnswers,
    currentIndex = currentIndex,
    deadline = NOW.plusMinutes(45),
    remainingSeconds = 45 * 60,
    totalSeconds = 90 * 60,
    isSaving = isSaving,
    appSwitchCount = appSwitchCount,
    isAppSwitchLocked = isAppSwitchLocked,
    enforceIntegrity = true,
    appSwitchLimit = 3,
    lockTier = lockTier,
)

@AdaptivePreviews
@Composable
private fun ExamListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExamListContent(
            uiState = ExamListUiState(exams = previewExams),
            onBack = {},
            onRefresh = {},
            onRetry = {},
            onQueryChange = {},
            onClearSearch = {},
            onExamClick = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun ExamDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExamDetailContent(
            uiState = ExamDetailUiState(
                isLoading = false,
                exam = previewExamDetail,
                displayStatus = ExamDisplayStatus.ONGOING,
            ),
            onBack = {},
            onRetry = {},
            onRefresh = {},
            onPrimaryAction = {},
            onRecheckIntegrity = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun ExamStartContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExamStartContent(
            uiState = ExamStartUiState(passcode = "MTK2026"),
            onBack = {},
            onPasscodeChange = {},
            onSubmit = {},
            onRecheckIntegrity = {},
        )
    }
}

/**
 * Mid-exam, integrity enforced on the pinning tier. This is the one to compare across the three
 * widths: compact and medium stack the question with the navigator behind "Lihat semua soal",
 * expanded splits them and moves "Selesai Ujian" into the navigation bar.
 */
@AdaptivePreviews
@Composable
private fun ExamRunnerContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExamRunnerContent(
            uiState = previewRunnerState(isSaving = true),
            onBack = {},
            onRetry = {},
            onJumpToQuestion = {},
            onPrevious = {},
            onNext = {},
            onFinish = {},
            onResponseChange = { _, _ -> },
        )
    }
}

/** The last question with the app-switch lock in force: the lock banner, and finish in place of next. */
@AdaptivePreviews
@Composable
private fun ExamRunnerLockedContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExamRunnerContent(
            uiState = previewRunnerState(
                currentIndex = previewQuestions.lastIndex,
                lockTier = ExamLockTier.NONE,
                isAppSwitchLocked = true,
                appSwitchCount = 3,
            ),
            onBack = {},
            onRetry = {},
            onJumpToQuestion = {},
            onPrevious = {},
            onNext = {},
            onFinish = {},
            onResponseChange = { _, _ -> },
        )
    }
}

@AdaptivePreviews
@Composable
private fun ExamResultContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExamResultContent(
            uiState = ExamResultUiState(
                isLoading = false,
                status = ExamAttemptStatus.GRADED,
                questions = previewQuestions.take(4),
                answers = previewAnswers,
                answerGrading = previewQuestions.take(4).associate { question ->
                    question.id to AnswerGrading(
                        isCorrect = question.order % 2 == 1,
                        earnedPoints = if (question.order % 2 == 1) 5 else 0,
                        feedback = if (question.type == QuestionType.ESSAY) {
                            "Langkahnya benar, tetapi substitusi titik keduanya belum ditulis."
                        } else {
                            null
                        },
                    )
                },
                totalScore = 82,
                showResults = true,
                showPoints = true,
                passingScore = 75,
            ),
            onBack = {},
            onRetry = {},
        )
    }
}
