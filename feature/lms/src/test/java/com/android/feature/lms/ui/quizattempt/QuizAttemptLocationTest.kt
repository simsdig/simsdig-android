package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.assessment.location.AssessmentLocation
import com.android.core.assessment.location.LocationService
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.appSwitchResult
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
import io.mockk.coVerify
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

/**
 * The position reports of a quiz that requires them (SG-733): one on open, one every five minutes while the attempt
 * is live, none after it, and none of their failures reaches the student.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizAttemptLocationTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()
    private val built = mutableListOf<ViewModel>()
    private val locationService = mockk<LocationService>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
        coEvery { locationService.getStartLocation(any()) } returns AssessmentLocation(-0.5, 117.1)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `an open attempt reports at once and then every five minutes`() = quizTest {
        startedWith(liveAttempt())
        assertEquals(listOf("reportQuizLocation:attempt-1:-0.5,117.1"), reports())

        advanceTimeBy(FIVE_MINUTES - 1)
        assertEquals(1, reports().size)
        advanceTimeBy(2)
        assertEquals(2, reports().size)
    }

    @Test
    fun `with the setting off the phone is never asked where it is`() = quizTest {
        startedWith(liveAttempt(requireLocation = false))
        advanceTimeBy(FIVE_MINUTES + 1)

        assertTrue(reports().isEmpty())
        coVerify(exactly = 0) { locationService.getStartLocation(any()) }
    }

    @Test
    fun `a finished attempt opened for its result reports nothing`() = quizTest {
        startedWith(liveAttempt(status = QuizAttemptStatus.GRADED))

        assertTrue(reports().isEmpty())
    }

    @Test
    fun `a missing fix or a failed report is skipped, and the next turn still goes`() = quizTest {
        coEvery { locationService.getStartLocation(any()) } returns null
        val vm = startedWith(liveAttempt())
        assertTrue(reports().isEmpty())

        coEvery { locationService.getStartLocation(any()) } returns AssessmentLocation(-0.5, 117.1)
        repository.locationReportAnswer = { Resource.Error("Masalah koneksi internet") }
        advanceTimeBy(FIVE_MINUTES + 1)
        assertEquals(1, reports().size)
        advanceTimeBy(FIVE_MINUTES + 1)
        assertEquals(2, reports().size)

        assertNull(vm.uiState.value.error)
        assertNull(vm.uiState.value.saveError)
        assertEquals(1, vm.uiState.value.questions.size)
    }

    @Test
    fun `handing in stops the reports`() = quizTest {
        val vm = startedWith(liveAttempt())
        repository.submitQuizAnswer = { Resource.Success(liveAttempt(status = QuizAttemptStatus.SUBMITTED)) }

        vm.submit()
        runCurrent()
        advanceTimeBy(FIVE_MINUTES * 2)

        assertEquals(1, reports().size)
    }

    @Test
    fun `a lock stops the reports`() = quizTest {
        val vm = startedWith(liveAttempt(enforceIntegrity = true))
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(3, 0, locked = true)) }

        vm.onAppBackgrounded()
        runCurrent()
        assertTrue(vm.uiState.value.isLockedOut)
        advanceTimeBy(FIVE_MINUTES * 2)

        assertEquals(1, reports().size)
    }

    @Test
    fun `an attempt taken over by another device stops the reports until it is back`() = quizTest {
        val vm = startedWith(liveAttempt())
        repository.submitQuizAnswer = {
            Resource.Error(LmsErrors.QUIZ_DEVICE_BOUND, code = LmsErrors.QUIZ_DEVICE_BOUND_CODE)
        }
        vm.submit()
        runCurrent()
        advanceTimeBy(FIVE_MINUTES * 2)
        assertEquals(1, reports().size)

        repository.getAttemptAnswer = { Resource.Success(liveAttempt()) }
        vm.retry()
        runCurrent()

        assertEquals(2, reports().size)
    }

    // ---- a start held back for want of a position ----

    /** Nothing is locked down while the fix is awaited or missing: the lockdown needs an open attempt. */
    @Test
    fun `a start without a position asks for one, locks nothing, and a retry goes on`() = quizTest {
        repository.startAttemptAnswer = {
            Resource.Error(LmsErrors.LOCATION_UNAVAILABLE, code = LmsErrors.QUIZ_LOCATION_REQUIRED_CODE)
        }
        val vm = viewModel()
        vm.start("quiz-1", null)
        runCurrent()

        assertTrue(vm.uiState.value.needsLocation)
        assertEquals(LmsErrors.LOCATION_UNAVAILABLE, vm.uiState.value.error)
        assertFalse(vm.uiState.value.integrityActive)

        repository.startAttemptAnswer = { Resource.Success(liveAttempt(enforceIntegrity = true)) }
        vm.retry()
        runCurrent()

        assertFalse(vm.uiState.value.needsLocation)
        assertTrue(vm.uiState.value.integrityActive)
    }

    @Test
    fun `any other failed start asks for no position`() = quizTest {
        repository.startAttemptAnswer = { Resource.Error("Batas percobaan telah tercapai") }
        val vm = viewModel()
        vm.start("quiz-1", null)
        runCurrent()

        assertFalse(vm.uiState.value.needsLocation)
    }

    // ---- harness ----

    private fun quizTest(body: suspend TestScope.() -> Unit) = tickingViewModelTest(built, body)

    private fun reports() = repository.calls.filter { it.startsWith("reportQuizLocation") }

    private fun liveAttempt(
        requireLocation: Boolean = true,
        enforceIntegrity: Boolean = false,
        status: QuizAttemptStatus = QuizAttemptStatus.IN_PROGRESS,
    ) = quizAttemptDetail(
        status = status,
        quiz = quizRef(
            requireLocation = requireLocation,
            enforceIntegrity = enforceIntegrity,
            appSwitchLimit = if (enforceIntegrity) 3 else 0,
        ),
        questions = listOf(essayQuestion()),
    )

    private fun viewModel() = QuizAttemptViewModel(
        StartQuizAttemptUseCase(repository),
        GetQuizAttemptUseCase(repository),
        SaveQuizAnswersUseCase(repository),
        SubmitQuizAttemptUseCase(repository),
        ReportQuizAppSwitchUseCase(repository),
        ReportQuizLocationUseCase(repository),
        locationService,
        ServerClock(elapsedRealtime = { 0L }),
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
    }
}
