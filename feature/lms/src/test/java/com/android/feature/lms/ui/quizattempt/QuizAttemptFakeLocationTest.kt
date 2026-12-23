package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.assessment.location.AssessmentLocation
import com.android.core.assessment.location.LocationService
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.ReportQuizLocationUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import com.android.feature.lms.essayQuestion
import com.android.feature.lms.quizAttemptDetail
import com.android.feature.lms.quizRef
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.tickingViewModelTest
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
import java.time.Instant

/**
 * A fake position on a strict quiz that requires one (SG-751): never reported, answering waits until "Coba lagi"
 * reads a real one, and meanwhile nothing is lost, the clock runs, handing in works and leaving costs nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizAttemptFakeLocationTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()
    private val built = mutableListOf<ViewModel>()
    private val locationService = mockk<LocationService>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
        position(REAL)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a fake position on open is not reported and blocks answering`() = quizTest {
        position(FAKE)
        val vm = startedWith(liveAttempt())

        assertTrue(reports().isEmpty())
        assertEquals(true, vm.uiState.value.locationBlock?.startsWith("Lokasi palsu terdeteksi"))
        assertFalse(vm.uiState.value.integrityActive)
        vm.onAnswerChange(QUESTION, ANSWER)
        vm.toggleFlag(QUESTION)
        assertFalse(vm.uiState.value.answers[QUESTION] == ANSWER)
        assertTrue(vm.uiState.value.flagged.isEmpty())
    }

    @Test
    fun `a fake position on a later report blocks answering`() = quizTest {
        val vm = startedWith(liveAttempt())
        assertNull(vm.uiState.value.locationBlock)

        position(FAKE)
        advanceTimeBy(FIVE_MINUTES + 1)
        assertTrue(vm.uiState.value.locationBlock != null)

        position(REAL)
        advanceTimeBy(FIVE_MINUTES)
        assertEquals(1, reports().size)
        assertTrue(vm.uiState.value.locationBlock != null)
    }

    @Test
    fun `coba lagi with a real position lifts the block, reports it, and the reports go on`() = quizTest {
        val vm = startedWith(liveAttempt())
        vm.onAnswerChange(QUESTION, ANSWER)
        position(FAKE)
        advanceTimeBy(FIVE_MINUTES + 1)

        position(REAL)
        vm.retryLocation()
        runCurrent()

        assertNull(vm.uiState.value.locationBlock)
        assertFalse(vm.uiState.value.isCheckingLocation)
        assertTrue(vm.uiState.value.integrityActive)
        assertEquals(ANSWER, vm.uiState.value.answers[QUESTION])
        assertEquals(2, reports().size)
        advanceTimeBy(FIVE_MINUTES + 1)
        assertEquals(3, reports().size)
    }

    @Test
    fun `coba lagi that reads a fake position or none keeps the block`() = quizTest {
        position(FAKE)
        val vm = startedWith(liveAttempt())
        val fakeMessage = vm.uiState.value.locationBlock

        position(null)
        vm.retryLocation()
        assertTrue(vm.uiState.value.isCheckingLocation)
        runCurrent()
        assertEquals(LmsErrors.LOCATION_UNAVAILABLE, vm.uiState.value.locationBlock)
        assertFalse(vm.uiState.value.isCheckingLocation)

        position(FAKE)
        vm.retryLocation()
        runCurrent()
        assertEquals(fakeMessage, vm.uiState.value.locationBlock)
        assertFalse(vm.uiState.value.isCheckingLocation)
        assertTrue(reports().isEmpty())
    }

    @Test
    fun `an answer given just before the block is still saved`() = quizTest {
        val vm = startedWith(liveAttempt())
        position(FAKE)
        advanceTimeBy(FIVE_MINUTES - 100)
        vm.onAnswerChange(QUESTION, ANSWER)
        advanceTimeBy(200)
        assertTrue(vm.uiState.value.locationBlock != null)
        assertTrue(repository.savedQuizAnswers.isEmpty())

        advanceTimeBy(801)

        assertEquals(mapOf(QUESTION to ANSWER), repository.savedQuizAnswers.single().first)
    }

    @Test
    fun `handing in works while blocked and sends the unsaved answers first`() = quizTest {
        val vm = startedWith(liveAttempt())
        position(FAKE)
        advanceTimeBy(FIVE_MINUTES - 100)
        vm.onAnswerChange(QUESTION, ANSWER)
        advanceTimeBy(200)

        vm.submit()
        runCurrent()

        assertEquals(
            listOf("saveQuizAnswers", "submitQuizAttempt"),
            repository.calls.filter { it == "saveQuizAnswers" || it == "submitQuizAttempt" },
        )
        assertTrue(vm.uiState.value.isFinished)
    }

    @Test
    fun `the clock keeps running while blocked, and time up hands in`() = quizTest {
        position(FAKE)
        val vm = startedWith(liveAttempt(durationMinutes = 10))

        advanceTimeBy(60_001)
        assertEquals(9 * 60L, vm.uiState.value.remainingSeconds)
        advanceTimeBy(9 * 60_000L)

        assertTrue("submitQuizAttempt" in repository.calls)
        assertTrue(vm.uiState.value.isFinished)
    }

    @Test
    fun `leaving the app while blocked is not counted`() = quizTest {
        position(FAKE)
        val vm = startedWith(liveAttempt())

        vm.onAppBackgrounded()
        runCurrent()

        assertTrue(repository.appSwitchReportIds.isEmpty())
    }

    @Test
    fun `a leave that failed to send goes once the block lifts`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = startedWith(liveAttempt())
        vm.onAppBackgrounded()
        runCurrent()
        position(FAKE)
        advanceTimeBy(FIVE_MINUTES + 1)
        val sent = repository.appSwitchReportIds.size
        advanceTimeBy(FIVE_MINUTES)
        assertEquals(sent, repository.appSwitchReportIds.size)

        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet") }
        position(REAL)
        vm.retryLocation()
        runCurrent()

        assertEquals(sent + 1, repository.appSwitchReportIds.size)
        assertEquals(repository.appSwitchReportIds.first(), repository.appSwitchReportIds.last())
    }

    @Test
    fun `a refused start locks nothing, and coba lagi starts the quiz`() = quizTest {
        repository.startAttemptAnswer = { Resource.Error(LmsErrors.FAKE_LOCATION) }
        val vm = viewModel()
        vm.start("quiz-1", null)
        runCurrent()

        assertEquals(LmsErrors.FAKE_LOCATION, vm.uiState.value.error)
        assertFalse(vm.uiState.value.needsLocation)
        assertFalse(vm.uiState.value.integrityActive)

        repository.startAttemptAnswer = { Resource.Success(liveAttempt()) }
        vm.retry()
        runCurrent()

        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.integrityActive)
    }

    @Test
    fun `without strict mode a fake position is reported and nothing is blocked`() = quizTest {
        position(FAKE)
        val vm = startedWith(liveAttempt(enforceIntegrity = false))

        assertEquals(1, reports().size)
        assertNull(vm.uiState.value.locationBlock)
    }

    // ---- harness ----

    private fun quizTest(body: suspend TestScope.() -> Unit) = tickingViewModelTest(built, body)

    private fun position(location: AssessmentLocation?) {
        coEvery { locationService.getStartLocation(any()) } returns location
    }

    private fun reports() = repository.calls.filter { it.startsWith("reportQuizLocation") }

    private fun liveAttempt(enforceIntegrity: Boolean = true, durationMinutes: Int? = null) = quizAttemptDetail(
        startedAt = STARTED_AT,
        quiz = quizRef(
            requireLocation = true,
            enforceIntegrity = enforceIntegrity,
            appSwitchLimit = if (enforceIntegrity) 3 else 0,
            durationMinutes = durationMinutes,
        ),
        questions = listOf(essayQuestion()),
    )

    // The wall clock follows the test's virtual time, so the countdown can run out.
    private fun viewModel() = QuizAttemptViewModel(
        StartQuizAttemptUseCase(repository),
        GetQuizAttemptUseCase(repository),
        SaveQuizAnswersUseCase(repository),
        SubmitQuizAttemptUseCase(repository),
        ReportQuizAppSwitchUseCase(repository),
        ReportQuizLocationUseCase(repository),
        locationService,
        ServerClock(
            elapsedRealtime = { 0L },
            wallClock = { Instant.parse(STARTED_AT).toEpochMilli() + dispatcher.scheduler.currentTime },
        ),
        SavedStateHandle(),
        AppLeaveReportGate(now = { 10_000L }),
    ).also { built += it }

    private fun TestScope.startedWith(attempt: QuizAttemptDetail): QuizAttemptViewModel {
        repository.startAttemptAnswer = { Resource.Success(attempt) }
        return viewModel().also {
            it.start("quiz-1", null)
            runCurrent()
        }
    }

    private companion object {
        const val FIVE_MINUTES = 5 * 60_000L
        const val STARTED_AT = "2026-08-01T07:00:00Z"
        const val QUESTION = "question-1"
        val ANSWER = AnswerResponse.Essay("Fotosintesis")
        val REAL = AssessmentLocation(-0.5, 117.1)
        val FAKE = AssessmentLocation(-0.5, 117.1, isMock = true)
    }
}
