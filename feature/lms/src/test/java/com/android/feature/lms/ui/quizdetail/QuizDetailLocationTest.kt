package com.android.feature.lms.ui.quizdetail

import com.android.core.assessment.location.AssessmentLocation
import com.android.core.assessment.location.LocationAccess
import com.android.core.assessment.location.LocationService
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.quiz
import com.android.feature.lms.quizAttemptSummary
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * "Mulai Mengerjakan" on a quiz that requires a position (SG-733): shut until the permission, GPS and a fix are all
 * there, open again as soon as they are, and never in the way of a live attempt or of a quiz with the setting off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizDetailLocationTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()
    private val locationService = mockk<LocationService>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
        repository.quizAttemptsAnswer = { Resource.Success(emptyList()) }
        coEvery { locationService.getStartLocation() } returns AssessmentLocation(-0.5, 117.1)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `mulai opens once a fix is in, and not before`() = runTest {
        val fix = CompletableDeferred<AssessmentLocation?>()
        coEvery { locationService.getStartLocation() } coAnswers { fix.await() }
        val vm = loaded()
        val effects = record(vm.effect)

        assertEquals(LocationFix.SEARCHING, vm.uiState.value.locationFix)
        assertFalse(vm.uiState.value.startEnabled)
        vm.startOrResume()
        advanceUntilIdle()
        assertTrue(effects.isEmpty())

        fix.complete(AssessmentLocation(-0.5, 117.1))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.startEnabled)
        vm.startOrResume()
        advanceUntilIdle()
        assertEquals(listOf(QuizDetailEffect.NavigateToTaking("quiz-1")), effects)
    }

    @Test
    fun `without the permission or with GPS off mulai stays shut and the phone is not searched`() = runTest {
        for (access in listOf(LocationAccess.PERMISSION_MISSING, LocationAccess.SERVICE_OFF)) {
            val vm = loaded(access = access)
            val effects = record(vm.effect)

            assertEquals(access, vm.uiState.value.locationBlock)
            assertFalse(vm.uiState.value.startEnabled)
            vm.startOrResume()
            advanceUntilIdle()
            assertTrue(effects.isEmpty())
        }
        coVerify(exactly = 0) { locationService.getStartLocation() }
    }

    @Test
    fun `turning GPS on searches, and turning it off again shuts mulai`() = runTest {
        val vm = loaded(access = LocationAccess.SERVICE_OFF)

        vm.onLocationAccessChange(LocationAccess.READY)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.startEnabled)

        vm.onLocationAccessChange(LocationAccess.SERVICE_OFF)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.startEnabled)
        assertEquals(LocationFix.NONE, vm.uiState.value.locationFix)
    }

    @Test
    fun `a fix that does not come can be tried again`() = runTest {
        coEvery { locationService.getStartLocation() } returns null
        val vm = loaded()
        assertEquals(LocationFix.FAILED, vm.uiState.value.locationFix)
        assertFalse(vm.uiState.value.startEnabled)

        coEvery { locationService.getStartLocation() } returns AssessmentLocation(-0.5, 117.1)
        vm.retryLocation()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.startEnabled)
    }

    @Test
    fun `a quiz with the setting off asks for nothing`() = runTest {
        val vm = loaded(quiz = quiz(), access = LocationAccess.PERMISSION_MISSING)

        assertFalse(vm.uiState.value.asksLocation)
        assertNull(vm.uiState.value.locationBlock)
        assertTrue(vm.uiState.value.startEnabled)
        coVerify(exactly = 0) { locationService.getStartLocation() }
    }

    @Test
    fun `staff and a student with no attempt left are not asked`() = runTest {
        assertFalse(loaded(permissions = listOf("own:course")).uiState.value.asksLocation)

        repository.quizAttemptsAnswer = { Resource.Success(listOf(quizAttemptSummary())) }
        assertFalse(loaded(quiz = quiz(requireLocation = true, maxAttempts = 1)).uiState.value.asksLocation)

        coVerify(exactly = 0) { locationService.getStartLocation() }
    }

    @Test
    fun `a live attempt asks for the position but continues without it`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Success(listOf(quizAttemptSummary(id = "attempt-9", status = QuizAttemptStatus.IN_PROGRESS)))
        }
        val vm = loaded(access = LocationAccess.SERVICE_OFF)
        val effects = record(vm.effect)

        assertTrue(vm.uiState.value.asksLocation)
        assertNull(vm.uiState.value.locationBlock)
        vm.openAttempt("attempt-9")
        advanceUntilIdle()

        assertEquals(listOf(QuizDetailEffect.NavigateToTaking("quiz-1")), effects)
    }

    // ---- with an access code ----

    @Test
    fun `GPS switched off under the open code dialog is told without a start`() = runTest {
        val vm = loaded(quiz = quiz(requireLocation = true, requiresPasscode = true))
        vm.startOrResume()
        vm.onPasscodeChange("ABCDEF")

        vm.onLocationAccessChange(LocationAccess.SERVICE_OFF)
        vm.submitPasscode()
        advanceUntilIdle()

        assertEquals(LocationAccess.SERVICE_OFF.message("Kuis"), vm.uiState.value.startError)
        assertFalse("startOrResumeQuizAttempt" in repository.calls)
    }

    @Test
    fun `a start refused for a setting turned on meanwhile reads the quiz again and asks`() = runTest {
        val vm = loaded(quiz = quiz(requiresPasscode = true), access = LocationAccess.PERMISSION_MISSING)
        vm.startOrResume()
        vm.onPasscodeChange("ABCDEF")
        repository.quizDetailAnswer = { Resource.Success(quiz(requireLocation = true, requiresPasscode = true)) }
        repository.startAttemptAnswer = {
            Resource.Error(LmsErrors.LOCATION_UNAVAILABLE, code = LmsErrors.QUIZ_LOCATION_REQUIRED_CODE)
        }

        vm.submitPasscode()
        advanceUntilIdle()

        assertEquals(LmsErrors.LOCATION_UNAVAILABLE, vm.uiState.value.startError)
        assertTrue(vm.uiState.value.asksLocation)
    }

    private fun TestScope.loaded(
        quiz: Quiz = quiz(requireLocation = true),
        access: LocationAccess = LocationAccess.READY,
        permissions: List<String> = listOf("submit:coursework"),
    ): QuizDetailViewModel {
        repository.quizDetailAnswer = { Resource.Success(quiz) }
        val session = mockk<SessionRepository>()
        every { session.getAbilityFlow() } returns flowOf(Ability.from(permissions))
        coEvery { session.getCachedUserId() } returns "student-b"
        return QuizDetailViewModel(
            GetQuizDetailUseCase(repository),
            GetQuizAttemptsUseCase(repository),
            session,
            StartQuizAttemptUseCase(repository),
            locationService,
        ).also {
            it.onLocationAccessChange(access)
            it.load("quiz-1")
            advanceUntilIdle()
        }
    }
}
