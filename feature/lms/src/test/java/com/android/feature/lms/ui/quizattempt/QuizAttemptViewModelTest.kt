package com.android.feature.lms.ui.quizattempt

import com.android.feature.lms.data.repository.LmsErrors
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.FAR_FUTURE
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.LONG_PAST
import com.android.feature.lms.choiceQuestion
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.ReportQuizLocationUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import com.android.feature.lms.essayQuestion
import com.android.feature.lms.orderingQuestion
import com.android.feature.lms.quizAttemptDetail
import com.android.feature.lms.quizRef
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.tickingViewModelTest
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * The kuis runner: which endpoint the screen opens with, when a keystroke reaches the server, and
 * what the clock does when it runs out.
 *
 * Two things shape every test here. The autosave is dirty-only and debounced at 800 ms, and it
 * reschedules **only after a successful save** — retrying a rejected one on a timer would spin
 * forever against a closed attempt. And the countdown compares against a real `ZonedDateTime.now()`
 * while `delay` is virtual, so it is driven with a deadline that is already past or comfortably in
 * the future rather than by trying to advance the wall clock. A ticking ViewModel also never gets
 * `advanceUntilIdle()`: the scheduler would never run out of work.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizAttemptViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()
    private val built = mutableListOf<ViewModel>()
    private val serverClock = ServerClock(elapsedRealtime = { 0L })

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- which of the two modes the screen opens in ----

    /** Review mode wins: an attempt id names one specific attempt, a quiz id only names the quiz. */
    @Test
    fun `an attempt id opens the attempt itself, never a new one`() = quizTest {
        val vm = viewModel()

        vm.start(quizId = "quiz-1", attemptId = "attempt-9")
        advanceUntilIdle()

        assertEquals(listOf("getQuizAttempt:attempt-9"), repository.calls)
    }

    @Test
    fun `a quiz id alone goes through start-or-resume`() = quizTest {
        val vm = viewModel()

        vm.start(quizId = "quiz-1", attemptId = null)
        advanceUntilIdle()

        assertEquals(listOf("startOrResumeQuizAttempt"), repository.calls)
    }

    @Test
    fun `an empty attempt id is not an attempt id`() = quizTest {
        val vm = viewModel()

        vm.start(quizId = "quiz-1", attemptId = "")
        advanceUntilIdle()

        assertEquals(listOf("startOrResumeQuizAttempt"), repository.calls)
    }

    @Test
    fun `neither id lands in the error state without calling anything`() = quizTest {
        val vm = viewModel()

        vm.start(quizId = null, attemptId = null)
        advanceUntilIdle()

        assertEquals("Kuis tidak ditemukan", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun `a 404 on start is unavailable, not a retryable error`() = quizTest {
        repository.startAttemptAnswer = {
            Resource.Error(LmsErrors.QUIZ_UNAVAILABLE, code = LmsErrors.QUIZ_NOT_FOUND_CODE)
        }
        val vm = viewModel()

        vm.start(quizId = "quiz-1", attemptId = null)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(LmsErrors.QUIZ_UNAVAILABLE, vm.uiState.value.error)
    }

    @Test
    fun `an old server's not-yet-open refusal stays a plain error`() = quizTest {
        repository.startAttemptAnswer = { Resource.Error("Kuis belum dibuka (quiz/start E-370010 400)") }
        val vm = viewModel()

        vm.start(quizId = "quiz-1", attemptId = null)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUnavailable)
        assertEquals("Kuis belum dibuka (quiz/start E-370010 400)", vm.uiState.value.error)
    }

    @Test
    fun `a second start is ignored, so re-entering the screen never spends an attempt`() = quizTest {
        val vm = viewModel()

        vm.start("quiz-1", null)
        vm.start("quiz-1", null)
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "startOrResumeQuizAttempt" })
    }

    @Test
    fun `a failed start is surfaced and retry asks again`() = quizTest {
        repository.startAttemptAnswer = { Resource.Error("Kuis tidak dapat dimulai (quiz/start E-170003 409)") }
        val vm = viewModel()
        vm.start("quiz-1", null)
        advanceUntilIdle()

        assertEquals("Kuis tidak dapat dimulai (quiz/start E-170003 409)", vm.uiState.value.error)

        repository.startAttemptAnswer = { Resource.Success(quizAttemptDetail()) }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals("attempt-1", vm.uiState.value.attemptId)
    }

    // ---- seeding ----

    /**
     * Every question gets an entry whether or not the server had one, so the UI never has to tell
     * "no answer yet" from "not loaded". ORDERING is seeded with the shuffled order itself, which is
     * why it already reads as answered — see `QuizAttemptUiStateTest`.
     */
    @Test
    fun `every question is seeded, and ordering is seeded with its shuffled order`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(questions = listOf(essayQuestion("essay-1"), orderingQuestion("ordering-1", order = 2))),
        )

        assertEquals(setOf("essay-1", "ordering-1"), vm.uiState.value.answers.keys)
        assertEquals(AnswerResponse.Essay(""), vm.uiState.value.answers["essay-1"])
        assertEquals(
            AnswerResponse.Ordering(listOf("item-a", "item-b", "item-c")),
            vm.uiState.value.answers["ordering-1"],
        )
    }

    @Test
    fun `an answer already saved on the server is kept over the empty seed`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(
                questions = listOf(essayQuestion("essay-1")),
                answers = mapOf("essay-1" to AnswerResponse.Essay("Jawaban tersimpan")),
            ),
        )

        assertEquals(AnswerResponse.Essay("Jawaban tersimpan"), vm.uiState.value.answers["essay-1"])
    }

    // ---- the autosave cycle ----

    @Test
    fun `an edit is not sent until the student stops for the debounce`() = quizTest {
        val vm = startedWith(quizAttemptDetail(questions = listOf(essayQuestion("essay-1"))))

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Karena turunannya nol"))
        advanceTimeBy(700)
        runCurrent()

        assertTrue(repository.savedQuizAnswers.isEmpty())

        advanceTimeBy(200)
        runCurrent()

        assertEquals(
            mapOf("essay-1" to AnswerResponse.Essay("Karena turunannya nol")),
            repository.savedQuizAnswers.single().first,
        )
    }

    /** Dirty-only: a question the student never touched must not be re-upserted. */
    @Test
    fun `only the questions actually edited travel in the payload`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(questions = listOf(essayQuestion("essay-1"), choiceQuestion("choice-1", order = 2))),
        )

        vm.onAnswerChange("choice-1", AnswerResponse.SingleChoice("opt-b"))
        advanceTimeBy(900)
        runCurrent()

        assertEquals(setOf("choice-1"), repository.savedQuizAnswers.single().first.keys)
    }

    /** The flag rides along with the answer row, so flagging has to dirty the question too. */
    @Test
    fun `flagging a question sends it with the full flag set`() = quizTest {
        val vm = startedWith(quizAttemptDetail(questions = listOf(essayQuestion("essay-1"))))

        vm.toggleFlag("essay-1")
        advanceTimeBy(900)
        runCurrent()

        val (payload, flagged) = repository.savedQuizAnswers.single()
        assertEquals(setOf("essay-1"), payload.keys)
        assertEquals(setOf("essay-1"), flagged)
        assertEquals(setOf("essay-1"), vm.uiState.value.flagged)
    }

    @Test
    fun `unflagging sends the question again with the flag cleared`() = quizTest {
        val vm = startedWith(quizAttemptDetail(questions = listOf(essayQuestion("essay-1"))))

        vm.toggleFlag("essay-1")
        advanceTimeBy(900)
        runCurrent()
        vm.toggleFlag("essay-1")
        advanceTimeBy(900)
        runCurrent()

        assertEquals(emptySet<String>(), repository.savedQuizAnswers.last().second)
        assertEquals(emptySet<String>(), vm.uiState.value.flagged)
    }

    /**
     * A rejected save is reported and deliberately not retried on a timer: against a closed attempt
     * that would spin forever. The ids stay dirty, so the next edit — or the pre-submit flush —
     * still carries them.
     */
    @Test
    fun `a rejected save is surfaced and never retried on its own`() = quizTest {
        repository.saveQuizAnswersAnswer = { Resource.Error("Gagal menyimpan jawaban (quiz/autosave 400)") }
        val vm = startedWith(quizAttemptDetail(questions = listOf(essayQuestion("essay-1"))))

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Jawaban"))
        advanceTimeBy(900)
        runCurrent()

        assertEquals("Gagal menyimpan jawaban (quiz/autosave 400)", vm.uiState.value.saveError)
        assertEquals(1, repository.savedQuizAnswers.size)

        advanceTimeBy(5_000)
        runCurrent()

        assertEquals("no timer picks it back up on its own", 1, repository.savedQuizAnswers.size)
    }

    @Test
    fun `a still-dirty question edited mid-save is picked up by the follow-up cycle`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(questions = listOf(essayQuestion("essay-1"), choiceQuestion("choice-1", order = 2))),
        )
        repository.writeGate = CompletableDeferred()

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Jawaban"))
        advanceTimeBy(900)
        runCurrent()

        vm.onAnswerChange("choice-1", AnswerResponse.SingleChoice("opt-b"))
        repository.writeGate!!.complete(Unit)
        advanceTimeBy(900)
        runCurrent()

        assertEquals(2, repository.savedQuizAnswers.size)
        assertEquals(setOf("choice-1"), repository.savedQuizAnswers.last().first.keys)
    }

    @Test
    fun `a finished attempt accepts no more edits`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(
                status = QuizAttemptStatus.SUBMITTED,
                questions = listOf(essayQuestion("essay-1")),
            ),
        )

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Jawaban baru"))
        vm.toggleFlag("essay-1")
        advanceTimeBy(2_000)
        runCurrent()

        assertEquals(AnswerResponse.Essay(""), vm.uiState.value.answers["essay-1"])
        assertTrue(repository.savedQuizAnswers.isEmpty())
    }

    // ---- submitting ----

    /** Submit carries no body — it grades what is already stored — so the flush comes first. */
    @Test
    fun `submitting flushes the pending answer before it grades`() = quizTest {
        val vm = startedWith(quizAttemptDetail(questions = listOf(essayQuestion("essay-1"))))

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Jawaban"))
        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("saveQuizAnswers", "submitQuizAttempt"), repository.calls)
        assertEquals(QuizAttemptStatus.SUBMITTED, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    /** Best-effort in the quiz's direction: the student's tap does not wait on the flush's outcome. */
    @Test
    fun `submitting goes ahead even when the flush was rejected`() = quizTest {
        repository.saveQuizAnswersAnswer = { Resource.Error("Gagal menyimpan jawaban") }
        val vm = startedWith(quizAttemptDetail(questions = listOf(essayQuestion("essay-1"))))

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Jawaban"))
        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.calls.contains("submitQuizAttempt"))
        assertEquals(QuizAttemptStatus.SUBMITTED, vm.uiState.value.status)
    }

    @Test
    fun `a submit already in flight is not sent twice`() = quizTest {
        val vm = startedWith(quizAttemptDetail())
        repository.inFlight = CompletableDeferred()

        vm.submit()
        runCurrent()

        assertTrue(vm.uiState.value.isSubmitting)

        vm.submit()
        runCurrent()
        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "submitQuizAttempt" })
    }

    @Test
    fun `an already finished attempt is not submitted again`() = quizTest {
        val vm = startedWith(quizAttemptDetail(status = QuizAttemptStatus.GRADED))

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun `a screen that never loaded has no attempt to submit`() = quizTest {
        val vm = viewModel()

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun `a refused submit is surfaced and leaves the attempt open`() = quizTest {
        repository.submitQuizAnswer = { Resource.Error("Gagal mengumpulkan kuis (quiz/submit 400)") }
        val vm = startedWith(quizAttemptDetail())

        vm.submit()
        advanceUntilIdle()

        assertEquals("Gagal mengumpulkan kuis (quiz/submit 400)", vm.uiState.value.submitError)
        assertEquals(QuizAttemptStatus.IN_PROGRESS, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    // ---- the countdown ----

    @Test
    fun `an untimed quiz with no deadline shows no countdown at all`() = quizTest {
        val vm = startedWith(quizAttemptDetail(quiz = quizRef(durationMinutes = null, dueAt = null)))

        assertNull(vm.uiState.value.remainingSeconds)
        assertFalse(vm.uiState.value.isTimeUp)
    }

    @Test
    fun `a deadline still ahead counts down towards it`() = quizTest {
        val vm = startedWith(quizAttemptDetail(quiz = quizRef(dueAt = FAR_FUTURE)))

        assertTrue("the clock has to be running", (vm.uiState.value.remainingSeconds ?: 0) > 0)
        assertFalse(vm.uiState.value.isTimeUp)
    }

    /**
     * Letting the clock run out finalizes the attempt here rather than leaving the student stuck
     * IN_PROGRESS with answers that never got scored — the server would refuse further autosaves
     * past the grace window anyway.
     */
    @Test
    fun `a deadline already past finishes the attempt on its own`() = quizTest {
        val vm = startedWith(quizAttemptDetail(quiz = quizRef(dueAt = LONG_PAST)), clearCalls = false)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isTimeUp)
        assertTrue(repository.calls.contains("submitQuizAttempt"))
        assertEquals(QuizAttemptStatus.SUBMITTED, vm.uiState.value.status)
        assertNull("the clock is put away once the attempt is no longer open", vm.uiState.value.remainingSeconds)
    }

    @Test
    fun `a phone clock running fast does not end the quiz before Core's deadline`() = quizTest {
        serverClock.onServerTime(Instant.now().minus(Duration.ofMinutes(10)).toEpochMilli())

        val vm = startedWith(
            quizAttemptDetail(quiz = quizRef(dueAt = Instant.now().minus(Duration.ofMinutes(5)).toString())),
            clearCalls = false,
        )

        assertFalse(vm.uiState.value.isTimeUp)
        assertFalse(repository.calls.contains("submitQuizAttempt"))
        assertTrue((vm.uiState.value.remainingSeconds ?: 0) in 290L..300L)
    }

    @Test
    fun `a phone clock running slow still ends the quiz at Core's deadline`() = quizTest {
        serverClock.onServerTime(Instant.now().plus(Duration.ofMinutes(10)).toEpochMilli())

        val vm = startedWith(
            quizAttemptDetail(quiz = quizRef(dueAt = Instant.now().plus(Duration.ofMinutes(5)).toString())),
            clearCalls = false,
        )

        assertTrue(vm.uiState.value.isTimeUp)
        assertTrue(repository.calls.contains("submitQuizAttempt"))
    }

    /** The deadline is the earlier of the two, so a spent duration closes a still-open `dueAt`. */
    @Test
    fun `a spent duration ends the attempt even when the quiz deadline is far away`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(
                startedAt = LONG_PAST,
                quiz = quizRef(durationMinutes = 30, dueAt = FAR_FUTURE),
            ),
        )
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isTimeUp)
    }

    @Test
    fun `an attempt that is already finished starts no countdown`() = quizTest {
        val vm = startedWith(
            quizAttemptDetail(status = QuizAttemptStatus.GRADED, quiz = quizRef(dueAt = FAR_FUTURE), totalScore = 80),
        )

        assertNull(vm.uiState.value.remainingSeconds)
        assertEquals(80, vm.uiState.value.totalScore)
    }

    @Test
    fun `an attempt started without a timestamp cannot derive a duration deadline`() = quizTest {
        val vm = startedWith(quizAttemptDetail(startedAt = null, quiz = quizRef(durationMinutes = 30, dueAt = null)))

        assertNull(vm.uiState.value.remainingSeconds)
        assertFalse(vm.uiState.value.isTimeUp)
    }

    @Test
    fun `the back intent leaves the screen`() = quizTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.back()
        advanceUntilIdle()

        assertEquals(listOf(QuizAttemptEffect.NavigateBack), effects)
    }

    // ---- a quiz bound to one device (SG-731) ----

    @Test
    fun `the save and the submit are told whether the quiz is bound to one device`() = quizTest {
        for (singleDevice in listOf(true, false)) {
            repository.singleDeviceFlags.clear()
            val vm = startedWith(boundAttempt(singleDevice))

            vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("a"))
            vm.submit()
            advanceUntilIdle()

            assertEquals(listOf(singleDevice, singleDevice), repository.singleDeviceFlags)
        }
    }

    @Test
    fun `a save refused because another device took over ends the answering on this one`() = quizTest {
        val vm = startedWith(boundAttempt(dueAt = FAR_FUTURE))
        assertTrue("the clock runs before the refusal", vm.uiState.value.remainingSeconds != null)
        repository.saveQuizAnswersAnswer = { deviceRefusal() }

        vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("a"))
        advanceTimeBy(1_000)
        runCurrent()

        val state = vm.uiState.value
        assertEquals(LmsErrors.QUIZ_DEVICE_BOUND, state.error)
        assertTrue("the error screen shows only without questions", state.questions.isEmpty())
        assertNull(state.saveError)
        assertNull("the clock must not submit from here", state.remainingSeconds)
        assertFalse(state.integrityActive)
        assertFalse(state.isSaving)
    }

    @Test
    fun `handing in from the wrong device stops at the save and never submits`() = quizTest {
        val vm = startedWith(boundAttempt())
        repository.saveQuizAnswersAnswer = { deviceRefusal() }

        vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("a"))
        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("saveQuizAnswers"), repository.calls)
        assertEquals(LmsErrors.QUIZ_DEVICE_BOUND, vm.uiState.value.error)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a submit refused for the device shows the same error, not one under the questions`() = quizTest {
        val vm = startedWith(boundAttempt())
        repository.submitQuizAnswer = { deviceRefusal() }

        vm.submit()
        advanceUntilIdle()

        assertEquals(LmsErrors.QUIZ_DEVICE_BOUND, vm.uiState.value.error)
        assertNull(vm.uiState.value.submitError)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    /** The teacher released the device: the retry reads the attempt again and answering goes on. */
    @Test
    fun `a retry after the release continues with the stored answers`() = quizTest {
        repository.startAttemptAnswer = { deviceRefusal() }
        val vm = viewModel()
        vm.start("quiz-1", null)
        advanceUntilIdle()
        assertEquals(LmsErrors.QUIZ_DEVICE_BOUND, vm.uiState.value.error)
        assertFalse(vm.uiState.value.isUnavailable)

        repository.startAttemptAnswer = {
            Resource.Success(boundAttempt().copy(answers = mapOf("question-1" to AnswerResponse.SingleChoice("b"))))
        }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(AnswerResponse.SingleChoice("b"), vm.uiState.value.answers["question-1"])
        assertTrue("the retry sends nothing of its own", repository.savedQuizAnswers.isEmpty())
        assertEquals("the retry never starts the next attempt", listOf(false, true), repository.startReopens)
    }

    /** Handed in on the other device meanwhile: the retry shows that result and spends no further attempt. */
    @Test
    fun `a retry after a refusal mid-quiz reads that attempt and never starts another`() = quizTest {
        val vm = startedWith(boundAttempt())
        repository.saveQuizAnswersAnswer = { deviceRefusal() }
        vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("a"))
        advanceUntilIdle()
        repository.getAttemptAnswer = {
            Resource.Success(quizAttemptDetail(status = QuizAttemptStatus.SUBMITTED, totalScore = 80))
        }
        repository.calls.clear()

        vm.retry()
        advanceUntilIdle()

        assertEquals(listOf("getQuizAttempt:attempt-1"), repository.calls)
        assertEquals(QuizAttemptStatus.SUBMITTED, vm.uiState.value.status)
    }

    /** The hand-in dialog was open when the refusal landed; stuck submitting, the screen could not be left. */
    @Test
    fun `handing in over the refusal does nothing and leaves the screen free`() = quizTest {
        val vm = startedWith(boundAttempt())
        repository.saveQuizAnswersAnswer = { deviceRefusal() }
        vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("a"))
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSubmitting)
        assertFalse("submitQuizAttempt" in repository.calls)
    }

    /** The save the hand-in made was still travelling when the student was back on the attempt. */
    @Test
    fun `a save that settles after the retry neither submits nor takes the questions away`() = quizTest {
        for (late in listOf<Resource<Set<String>>>(deviceRefusal(), Resource.Error("timeout"))) {
            repository.getAttemptAnswer = { Resource.Success(boundAttempt()) }
            repository.saveQuizAnswersAnswer = { deviceRefusal() }
            repository.submitQuizAnswer = { deviceRefusal() }
            val vm = startedWith(boundAttempt())
            val slow = CompletableDeferred<Unit>()
            repository.writeGate = slow
            vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("a"))
            vm.submit()
            runCurrent()

            // An autosave next to it is refused first.
            repository.writeGate = null
            vm.onAnswerChange("question-1", AnswerResponse.SingleChoice("b"))
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(LmsErrors.QUIZ_DEVICE_BOUND, vm.uiState.value.error)
            vm.retry()
            runCurrent()

            repository.saveQuizAnswersAnswer = { late }
            slow.complete(Unit)
            advanceUntilIdle()

            assertNull(vm.uiState.value.error)
            assertEquals(1, vm.uiState.value.questions.size)
            assertNull(vm.uiState.value.saveError)
            assertFalse("submitQuizAttempt" in repository.calls)
        }
    }

    private fun boundAttempt(singleDevice: Boolean = true, dueAt: String? = null) = quizAttemptDetail(
        quiz = quizRef(dueAt = dueAt, singleDevice = singleDevice),
        questions = listOf(choiceQuestion("question-1")),
    )

    private fun <T> deviceRefusal(): Resource<T> =
        Resource.Error(LmsErrors.QUIZ_DEVICE_BOUND, code = LmsErrors.QUIZ_DEVICE_BOUND_CODE)

    // ---- harness ----

    private fun quizTest(body: suspend TestScope.() -> Unit) = tickingViewModelTest(built, body)

    private fun viewModel() = QuizAttemptViewModel(
        StartQuizAttemptUseCase(repository),
        GetQuizAttemptUseCase(repository),
        SaveQuizAnswersUseCase(repository),
        SubmitQuizAttemptUseCase(repository),
        ReportQuizAppSwitchUseCase(repository),
        ReportQuizLocationUseCase(repository),
        mockk(),
        serverClock,
        SavedStateHandle(),
    ).also { built += it }

    /**
     * A ViewModel already showing [attempt]. `runCurrent()` rather than `advanceUntilIdle()`: an
     * attempt with a live deadline leaves a one-second ticker behind that the scheduler would never
     * run out of.
     */
    private fun TestScope.startedWith(
        attempt: QuizAttemptDetail,
        clearCalls: Boolean = true,
    ): QuizAttemptViewModel {
        repository.startAttemptAnswer = { Resource.Success(attempt) }
        return viewModel().also {
            it.start("quiz-1", null)
            runCurrent()
            // A deadline already past auto-submits during that very `runCurrent`, so the countdown
            // tests keep the log rather than clearing the call they are about to assert on.
            if (clearCalls) repository.calls.clear()
        }
    }
}
