package com.android.feature.cbt.ui.examrunner

import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.appSwitchResult
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.question
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

/**
 * A message sent directly before the page closes still reaches the student (SG-770). Runs the real [ToastManager] and
 * the page's own handler, as the view model alone cannot show it: there the message was sent, and lost on the way.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerEffectOrderTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    /** What the student sees, in order: a toast or the page that opens. */
    private val seen = mutableListOf<String>()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `answers that came too late are named, and the proof page opens`() = harness.runnerTest {
        repository.saveAnswer = { Resource.Error("${CbtErrors.ATTEMPT_CLOSED} (E-310022)") }
        val vm = shownRunner(deadline = LocalDateTime.now().plusMinutes(10))
        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))

        harness.serverClock.onServerTime(System.currentTimeMillis() + 11 * 60_000L)
        settleAfter(1_000)

        assertEquals(
            listOf("1 jawaban terakhir mungkin tidak ikut terkumpul karena waktu ujian sudah habis.", PROOF),
            seen,
        )
    }

    @Test
    fun `a refused answer is named although the hand-in follows directly`() = harness.runnerTest {
        repository.saveAnswer = { Resource.Success(setOf("q-1")) }
        val vm = shownRunner(deadline = null)

        vm.selectAnswer("q-1", AnswerResponse.MultipleChoice(setOf("opt-a", "opt-b")))
        vm.submit()
        settle()

        assertEquals(2, seen.size)
        assertEquals("Jawaban soal nomor 1 tidak tersimpan", seen.first().take(36))
        assertEquals(PROOF, seen.last())
    }

    @Test
    fun `a counted leave is told although the leave dialog opens directly after it`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 1, remainingWarnings = 2)) }
        val report = CompletableDeferred<Unit>()
        repository.appSwitchInFlight = report
        val vm = shownRunner(deadline = null)

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        vm.leave()
        report.complete(Unit)
        settle()

        assertEquals(2, seen.size)
        assertEquals("Pelanggaran", seen.first().take(11))
        assertEquals(LEAVE_DIALOG, seen.last())
    }

    private fun TestScope.shownRunner(deadline: LocalDateTime?): ExamRunnerViewModel {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(deadline = deadline, questions = listOf(question(id = "q-1"))))
        }
        // As GlobalToast does it.
        backgroundScope.launch {
            ToastManager.toastEvents.collectLatest {
                seen += it.message
                delay(it.durationMs)
            }
        }
        val navController = mockk<NavController>(relaxed = true) {
            every { navigate(any<String>(), any<NavOptionsBuilder.() -> Unit>()) } answers { seen += firstArg<String>() }
        }
        val vm = harness.started()
        backgroundScope.launch {
            handleEffects(vm.effect, navController, closeDialogs = {}, askToLeave = { seen += LEAVE_DIALOG })
        }
        settle()
        return vm
    }

    private companion object {
        val PROOF = CbtRoutes.examProof("exam-1", "attempt-1")
        const val LEAVE_DIALOG = "leave dialog"
    }
}
