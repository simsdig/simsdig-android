package com.android.feature.cbt.ui.examrunner

import com.android.core.common.Resource
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.question
import com.android.feature.cbt.record
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.core.assessment.location.AssessmentLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The pin gate (SG-479): on an exam that enforces integrity the questions stay covered until the app
 * is pinned, since an unpinned app lets notifications through and leaves by Home or Recents. A device
 * that never pins can be waived through after a few tries, so no student is stranded.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerPinGateTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `an enforced exam is gated until the app is pinned`() = harness.runnerTest {
        val vm = integrityRunner()

        assertTrue(vm.uiState.value.needsPin)

        vm.onLockTierChanged(ExamLockTier.PINNED)
        assertFalse(vm.uiState.value.needsPin)
    }

    @Test
    fun `a device-owner lock opens the gate too`() = harness.runnerTest {
        val vm = integrityRunner()

        vm.onLockTierChanged(ExamLockTier.LOCKED)

        assertFalse(vm.uiState.value.needsPin)
    }

    @Test
    fun `an exam that does not enforce integrity is never gated`() = harness.runnerTest {
        val vm = loadedRunner()

        assertFalse(vm.uiState.value.integrityActive)
        assertFalse(vm.uiState.value.needsPin)
    }

    @Test
    fun `asking to pin asks the lockdown again and counts the attempt`() = harness.runnerTest {
        val vm = integrityRunner()

        vm.requestPin()
        vm.requestPin()

        assertEquals(2, vm.uiState.value.lockTaskRequest)
        assertEquals(2, vm.uiState.value.pinAttempts)
    }

    @Test
    fun `asking to pin does nothing once the app is pinned`() = harness.runnerTest {
        val vm = integrityRunner()
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.requestPin()

        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `the waiver is offered only after enough attempts on a device that never pinned`() =
        harness.runnerTest {
            val vm = integrityRunner()

            repeat(PIN_ATTEMPTS_BEFORE_WAIVER - 1) { vm.requestPin() }
            assertFalse(vm.uiState.value.canWaivePin)
            vm.continueWithoutPin()
            assertTrue("too early to waive", vm.uiState.value.needsPin)

            vm.requestPin()
            assertTrue(vm.uiState.value.canWaivePin)
            vm.continueWithoutPin()
            assertFalse(vm.uiState.value.needsPin)
        }

    @Test
    fun `a device that pinned once is never waived through after an unpin`() = harness.runnerTest {
        val vm = integrityRunner()
        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onLockTierChanged(ExamLockTier.NONE)

        repeat(PIN_ATTEMPTS_BEFORE_WAIVER) { vm.requestPin() }
        vm.continueWithoutPin()

        assertFalse(vm.uiState.value.canWaivePin)
        assertTrue(vm.uiState.value.needsPin)
    }

    @Test
    fun `a pin that lands after a waiver ends the waiver`() = harness.runnerTest {
        val vm = integrityRunner()
        repeat(PIN_ATTEMPTS_BEFORE_WAIVER) { vm.requestPin() }
        vm.continueWithoutPin()

        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onLockTierChanged(ExamLockTier.NONE)

        assertTrue("the unpin is gated again", vm.uiState.value.needsPin)
    }

    @Test
    fun `an unpin mid-exam warns the student`() = harness.runnerTest {
        val vm = integrityRunner()
        val effects = record(vm.effect)
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()

        assertEquals(1, effects.filterIsInstance<ExamRunnerEffect.ShowUnpinnedWarning>().size)
        assertTrue(vm.uiState.value.needsPin)
    }

    @Test
    fun `the pin being released when the exam ends raises no warning`() = harness.runnerTest {
        val vm = loadedRunner()
        val effects = record(vm.effect)
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()

        assertTrue(effects.filterIsInstance<ExamRunnerEffect.ShowUnpinnedWarning>().isEmpty())
        assertTrue(repository.appSwitchCalls.isEmpty())
    }

    @Test
    fun `an unpin mid-exam is reported as an app switch`() = harness.runnerTest {
        val vm = integrityRunner()
        val effects = record(vm.effect)
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()

        assertEquals(1, repository.appSwitchCalls.size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertEquals(1, effects.filterIsInstance<ExamRunnerEffect.ShowAppSwitchWarning>().size)
    }

    @Test
    fun `an unpin and then leaving the app is one app switch`() = harness.runnerTest {
        val vm = integrityRunner()
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()
        harness.elapsedRealtimeMs += 2_000
        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        settle()

        assertEquals(1, repository.appSwitchCalls.size)
    }

    @Test
    fun `an unpin read only after the student is back is not counted again`() = harness.runnerTest {
        val vm = integrityRunner()
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.onAppBackgrounded()
        settle()
        harness.elapsedRealtimeMs += 2_000
        vm.onAppForegrounded()
        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()

        assertEquals(1, repository.appSwitchCalls.size)
    }

    @Test
    fun `every unpin after a re-pin counts`() = harness.runnerTest {
        val vm = integrityRunner()
        vm.onLockTierChanged(ExamLockTier.PINNED)

        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()
        harness.elapsedRealtimeMs += 2_000
        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()

        assertEquals(2, repository.appSwitchCalls.size)
    }

    @Test
    fun `a pin kept through the screen going off still counts its unpin`() = harness.runnerTest {
        val vm = integrityRunner()
        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onAppBackgrounded()
        settle()
        harness.elapsedRealtimeMs += 2_000
        vm.onAppForegrounded()
        settle()

        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onLockTierChanged(ExamLockTier.NONE)
        settle()

        assertEquals(2, repository.appSwitchCalls.size)
    }

    @Test
    fun `an overlay on an exam waived through unpinned is reported as an app switch`() = harness.runnerTest {
        val vm = waivedRunner()

        vm.onAppPaused()
        settle()
        vm.onAppResumed()

        assertEquals(1, repository.appSwitchCalls.size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
    }

    @Test
    fun `an overlay and then leaving the app is one app switch`() = harness.runnerTest {
        val vm = waivedRunner()

        vm.onAppPaused()
        settle()
        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        vm.onAppResumed()
        settle()

        assertEquals(1, repository.appSwitchCalls.size)
    }

    @Test
    fun `every overlay after the student is back counts`() = harness.runnerTest {
        val vm = waivedRunner()

        vm.onAppPaused()
        settle()
        vm.onAppResumed()
        harness.elapsedRealtimeMs += 2_000
        vm.onAppPaused()
        settle()

        assertEquals(2, repository.appSwitchCalls.size)
    }

    @Test
    fun `a pause while pinned or behind the pin gate is not an app switch`() = harness.runnerTest {
        val vm = integrityRunner()

        vm.onAppPaused()
        settle()
        vm.onAppResumed()
        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onAppPaused()
        settle()

        assertTrue(repository.appSwitchCalls.isEmpty())
    }

    @Test
    fun `a pause on an exam that does not enforce integrity is not an app switch`() = harness.runnerTest {
        val vm = loadedRunner()

        vm.onAppPaused()
        settle()

        assertTrue(repository.appSwitchCalls.isEmpty())
    }

    private fun TestScope.waivedRunner(): ExamRunnerViewModel = integrityRunner().also {
        repeat(PIN_ATTEMPTS_BEFORE_WAIVER) { _ -> it.requestPin() }
        it.continueWithoutPin()
        assertFalse(it.uiState.value.needsPin)
    }

    private fun TestScope.loadedRunner(): ExamRunnerViewModel {
        harness.locationAnswer = { AssessmentLocation(latitude = -0.5, longitude = 117.1) }
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(questions = listOf(question(id = "q-1"))))
        }
        val vm = harness.started()
        settle()
        return vm
    }

    private fun TestScope.integrityRunner(): ExamRunnerViewModel {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        return loadedRunner().also { assertTrue(it.uiState.value.integrityActive) }
    }
}
