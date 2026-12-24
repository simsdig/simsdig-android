package com.android.feature.cbt.ui.examrunner

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.appSwitchResult
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.question
import com.android.feature.cbt.record
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
import com.android.feature.cbt.submitResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

/** An exam whose time ran out is handed in for as long as the server has not confirmed it (SG-770). */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerHandInRetryTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    private val toProof = ExamRunnerEffect.NavigateToProof("exam-1", "attempt-1")

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a hand-in that failed is tried again and ends once, on the proof page`() = harness.runnerTest {
        repository.submitAnswer = { if (it == 1) Resource.Error("Error 502") else Resource.Success(submitResult()) }
        val vm = liveRunner()
        val effects = record(vm.effect)

        timeRunsOut()
        assertEquals(1, repository.submitCalls.size)
        assertTrue(vm.uiState.value.isHandInPending)
        assertEquals("Error 502", vm.uiState.value.submitError)

        settleAfter(5_000)
        assertEquals(2, repository.submitCalls.size)
        assertTrue(vm.uiState.value.isSubmitted)
        assertFalse(vm.uiState.value.isHandInPending)

        settleAfter(600_000)
        assertEquals(2, repository.submitCalls.size)
        assertEquals(listOf<ExamRunnerEffect>(toProof), effects)
    }

    @Test
    fun `the tries follow after 5, 10 and 20 seconds, then every 30`() = harness.runnerTest {
        repository.submitAnswer = { offline() }
        liveRunner()

        timeRunsOut()

        listOf(5, 10, 20, 30, 30, 30).forEachIndexed { index, seconds ->
            settleAfter(seconds * 1_000L - 1)
            assertEquals("just before $seconds s", index + 1, repository.submitCalls.size)
            settleAfter(1)
            assertEquals("after $seconds s", index + 2, repository.submitCalls.size)
        }
    }

    @Test
    fun `an answer not saved yet is sent before the hand-in once the connection is back`() = harness.runnerTest {
        val vm = liveRunner()
        val effects = record(vm.effect)
        goOffline()
        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))

        timeRunsOut()
        assertTrue("the paper must not be handed in without the answer", repository.submitCalls.isEmpty())

        settleAfter(10_000)
        repository.saveAnswer = { Resource.Success(emptySet()) }
        repository.submitAnswer = { Resource.Success(submitResult()) }
        settleAfter(5_000)

        assertEquals(setOf("q-1"), repository.saveCalls.last().keys)
        assertEquals(1, repository.submitCalls.size)
        assertEquals(listOf<ExamRunnerEffect>(toProof), effects)
    }

    /** Core takes answers until 30 seconds after the end, but the hand-in for as long as the attempt is open. */
    @Test
    fun `an answer refused as too late does not hold back the hand-in, and the student is told`() = harness.runnerTest {
        val vm = liveRunner()
        val effects = record(vm.effect)
        goOffline()
        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        vm.selectAnswer("q-2", AnswerResponse.SingleChoice("opt-b"))

        timeRunsOut()
        settleAfter(90_000)
        assertTrue(repository.submitCalls.isEmpty())

        repository.saveAnswer = { Resource.Error("${CbtErrors.ATTEMPT_CLOSED} (E-310022)") }
        repository.submitAnswer = { Resource.Success(submitResult()) }
        settleAfter(30_000)

        assertEquals(1, repository.submitCalls.size)
        assertEquals(
            listOf(
                ExamRunnerEffect.ShowAnswersRefused(
                    "2 jawaban terakhir mungkin tidak ikut terkumpul karena waktu ujian sudah habis.",
                ),
                toProof,
            ),
            effects,
        )
    }

    @Test
    fun `a retry that finds the attempt closed ends on the proof page`() = harness.runnerTest {
        repository.submitAnswer = { if (it == 1) offline() else Resource.Error(CbtErrors.ATTEMPT_CLOSED) }
        val vm = liveRunner()
        val effects = record(vm.effect)

        timeRunsOut()
        settleAfter(600_000)

        assertEquals(2, repository.submitCalls.size)
        assertEquals(listOf<ExamRunnerEffect>(toProof), effects)
    }

    @Test
    fun `a retry that finds the attempt gone ends on the exam page`() = harness.runnerTest {
        repository.submitAnswer = { if (it == 1) offline() else Resource.Error(CbtErrors.ATTEMPT_GONE) }
        val vm = liveRunner()
        val effects = record(vm.effect)

        timeRunsOut()
        settleAfter(600_000)

        assertEquals(2, repository.submitCalls.size)
        assertTrue(effects.single() is ExamRunnerEffect.AttemptUnreachable)
        assertFalse(vm.uiState.value.isHandInPending)
    }

    @Test
    fun `a hand-in by hand still running at the end is waited for, and retried when it fails`() = harness.runnerTest {
        val answer = CompletableDeferred<Unit>()
        repository.submitInFlight = answer
        repository.submitAnswer = { if (it == 1) offline() else Resource.Success(submitResult()) }
        val vm = liveRunner()

        vm.submit()
        timeRunsOut()
        settleAfter(60_000)
        assertEquals(1, repository.submitCalls.size)

        answer.complete(Unit)
        settle()

        assertEquals(2, repository.submitCalls.size)
        assertTrue(vm.uiState.value.isSubmitted)
    }

    @Test
    fun `an error from before the end is not shown as the reason the hand-in failed`() = harness.runnerTest {
        repository.submitAnswer = { offline() }
        val vm = liveRunner()
        vm.submit()
        settle()
        assertEquals(CbtErrors.CONNECTION_ERROR, vm.uiState.value.submitError)

        repository.submitInFlight = CompletableDeferred()
        timeRunsOut()

        assertNull(vm.uiState.value.submitError)
    }

    @Test
    fun `the reason stays on the page while the next try runs`() = harness.runnerTest {
        repository.submitAnswer = { offline() }
        val vm = liveRunner()
        timeRunsOut()

        repository.submitInFlight = CompletableDeferred()
        settleAfter(5_000)

        assertTrue(vm.uiState.value.isSubmitting)
        assertEquals(CbtErrors.CONNECTION_ERROR, vm.uiState.value.submitError)
    }

    @Test
    fun `coming back to the app or tapping Coba lagi tries at once, never twice at a time`() = harness.runnerTest {
        repository.submitAnswer = { offline() }
        val vm = liveRunner()
        timeRunsOut()
        settleAfter(6_000)
        assertEquals(2, repository.submitCalls.size)

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        settle()
        assertEquals(3, repository.submitCalls.size)

        repository.submitInFlight = CompletableDeferred()
        vm.submit()
        vm.submit()
        vm.onAppForegrounded()
        settleAfter(60_000)
        assertEquals(4, repository.submitCalls.size)
    }

    @Test
    fun `coming back to the app before the end hands nothing in`() = harness.runnerTest {
        val vm = liveRunner()

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        settle()

        assertTrue(repository.submitCalls.isEmpty())
    }

    @Test
    fun `a try without an answer says so after 5 seconds, lets the student leave, and still counts`() =
        harness.runnerTest {
            val answer = CompletableDeferred<Unit>()
            repository.submitInFlight = answer
            val vm = liveRunner()
            val effects = record(vm.effect)

            timeRunsOut()
            settleAfter(4_999)
            assertEquals("Mengumpulkan jawaban…", vm.uiState.value.handInMessage)
            settleAfter(1)
            assertEquals("Ujian belum terkumpul", vm.uiState.value.handInTitle)
            assertTrue(vm.uiState.value.isSubmitting)

            vm.leave()
            vm.leave()
            settle()
            assertEquals(listOf<ExamRunnerEffect>(ExamRunnerEffect.Leave), effects)

            answer.complete(Unit)
            settleAfter(600_000)
            assertEquals(1, repository.submitCalls.size)
            assertEquals(listOf(ExamRunnerEffect.Leave, toProof), effects)
        }

    /** The student confirmed the cost of a warning, not that the exam stays open. */
    @Test
    fun `a back-out still being reported at the end does not leave the exam`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        repository.submitAnswer = { offline() }
        val report = CompletableDeferred<Unit>()
        repository.appSwitchInFlight = report
        val vm = liveRunner()
        val effects = record(vm.effect)
        vm.leave()
        assertTrue(vm.uiState.value.isLeaving)

        timeRunsOut()
        report.complete(Unit)
        settle()

        assertFalse(effects.contains(ExamRunnerEffect.Leave))
        assertFalse(vm.uiState.value.isLeaving)
        assertTrue(vm.uiState.value.isHandInPending)
    }

    @Test
    fun `an attempt locked meanwhile is not handed in again`() = harness.runnerTest {
        repository.submitAnswer = { offline() }
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(locked = true)) }
        val report = CompletableDeferred<Unit>()
        repository.appSwitchInFlight = report
        val vm = liveRunner()
        vm.onAppBackgrounded()

        timeRunsOut()
        report.complete(Unit)
        settleAfter(600_000)

        assertEquals(1, repository.submitCalls.size)
        assertFalse(vm.uiState.value.isHandInPending)
    }

    private fun <T> offline(): Resource<T> = Resource.Error(CbtErrors.CONNECTION_ERROR)

    private fun goOffline() {
        repository.saveAnswer = { offline() }
        repository.submitAnswer = { offline() }
    }

    /** Two questions and ten minutes left. */
    private fun TestScope.liveRunner(): ExamRunnerViewModel {
        val deadline = LocalDateTime.now().plusMinutes(10)
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(deadline = deadline, questions = listOf(question(id = "q-1"), question(id = "q-2"))),
            )
        }
        return harness.started().also { settle() }
    }

    /** Moves the server's clock past the deadline and lets the countdown see it. */
    private fun TestScope.timeRunsOut() {
        harness.serverClock.onServerTime(System.currentTimeMillis() + 11 * 60_000L)
        settleAfter(1_000)
    }
}
