package com.android.feature.cbt.ui.examrunner

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.BARE_404_BODY
import com.android.feature.cbt.EMPTY_ERRORS_404_BODY
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.UNPARSEABLE_404_BODY
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.question
import com.android.feature.cbt.record
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
import com.android.feature.cbt.util.ExamLocation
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
 * AND-133, at the layer that actually ends the exam.
 *
 * `CbtErrors` decides what a refusal *means* and `CbtAttemptGoneErrorsTest` pins that table;
 * `CbtRepositoryImplTest` pins which mapper each endpoint is wired to. This file pins what the
 * runner then does with the answer — because `handleIfAttemptUnreachable` is what cancels
 * `countdownJob`, `micPollJob`, `locationReportJob` and `integrityJob`, blanks `answers` and fires
 * `AttemptUnreachable`. A regression that only reaches this far still ends a live exam and discards
 * the student's work.
 *
 * Every message below is produced by the real `CbtErrors` mapper for the endpoint under test, from
 * a real error body — not hand-written — so the pairing between the two layers is asserted rather
 * than assumed.
 *
 * "All four jobs untouched" is read as: the mic poll still ticks, the location report still ticks,
 * the integrity monitor still reports, and the autosave debounce still fires. (The countdown is the
 * fourth job and is cancelled on the same line, but with a wall-clock deadline a test scheduler
 * cannot move, its liveness has no observable difference either way.)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerAttemptUnreachableTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun bare404(mapper: (Int, String?) -> String) = mapper(404, BARE_404_BODY)

    private fun attemptGone(mapper: (Int, String?) -> String) =
        mapper(404, errorBody(CbtErrors.ATTEMPT_GONE_CODE))

    // ---- the mic poll, the loop AND-133 was actually reported against --------------------------

    @Test
    fun `a bare 404 from the mic poll leaves the exam running`() = harness.runnerTest {
        repository.micStateAnswer = { Resource.Error(bare404(CbtErrors::microphoneStateErrorMessage)) }

        val vm = loadedRunner()

        assertSurvived(vm)
    }

    @Test
    fun `an unreadable 404 body from the mic poll leaves the exam running too`() = harness.runnerTest {
        repository.micStateAnswer = { attempt ->
            val body = if (attempt % 2 == 0) UNPARSEABLE_404_BODY else EMPTY_ERRORS_404_BODY
            Resource.Error(CbtErrors.microphoneStateErrorMessage(404, body))
        }

        val vm = loadedRunner()

        assertSurvived(vm)
    }

    @Test
    fun `an E-310002 from the mic poll ends the attempt and drops the answers`() = harness.runnerTest {
        repository.micStateAnswer = { Resource.Error(attemptGone(CbtErrors::microphoneStateErrorMessage)) }

        val vm = loadedRunner()

        assertTornDown(vm)
    }

    // ---- the camera upload ---------------------------------------------------------------------

    @Test
    fun `a bare 404 from a camera frame leaves the exam running`() = harness.runnerTest {
        repository.cameraFrameAnswer = { Resource.Error(bare404(CbtErrors::cameraFrameErrorMessage)) }

        val vm = loadedRunner()
        vm.onCameraFrameCaptured(ByteArray(1))
        settle()

        assertEquals(1, repository.cameraFrameCalls.size)
        assertSurvived(vm)
    }

    @Test
    fun `an E-310002 from a camera frame ends the attempt and drops the answers`() =
        harness.runnerTest {
            repository.cameraFrameAnswer = { Resource.Error(attemptGone(CbtErrors::cameraFrameErrorMessage)) }

            val vm = loadedRunner()
            vm.onCameraFrameCaptured(ByteArray(1))
            settle()

            assertTornDown(vm)
        }

    // ---- the audio upload ----------------------------------------------------------------------

    @Test
    fun `a bare 404 from an audio chunk leaves the exam running`() = harness.runnerTest {
        repository.audioChunkAnswer = { Resource.Error(bare404(CbtErrors::audioChunkErrorMessage)) }

        val vm = loadedRunner()
        vm.onAudioChunkCaptured(ByteArray(1))
        settle()

        assertEquals(1, repository.audioChunkCalls.size)
        assertSurvived(vm)
    }

    @Test
    fun `an E-310002 from an audio chunk ends the attempt and drops the answers`() =
        harness.runnerTest {
            repository.audioChunkAnswer = { Resource.Error(attemptGone(CbtErrors::audioChunkErrorMessage)) }

            val vm = loadedRunner()
            vm.onAudioChunkCaptured(ByteArray(1))
            settle()

            assertTornDown(vm)
        }

    // ---- the location report -------------------------------------------------------------------

    @Test
    fun `a bare 404 from the location report leaves the exam running`() = harness.runnerTest {
        repository.locationReportAnswer = { Resource.Error(bare404(CbtErrors::locationReportErrorMessage)) }

        val vm = loadedRunner()

        assertEquals(1, repository.locationReportCalls.size)
        assertSurvived(vm)
    }

    @Test
    fun `an E-310002 from the location report ends the attempt and drops the answers`() =
        harness.runnerTest {
            repository.locationReportAnswer = {
                Resource.Error(attemptGone(CbtErrors::locationReportErrorMessage))
            }

            val vm = loadedRunner()

            assertTornDown(vm)
        }

    // ---- the integrity-violation report ---------------------------------------------------------

    @Test
    fun `a bare 404 from an integrity-violation report leaves the exam running`() =
        harness.runnerTest {
            repository.integrityViolationAnswer = {
                Resource.Error(bare404(CbtErrors::integrityViolationErrorMessage))
            }

            val vm = loadedRunner()
            vm.onScreenRecordingDetected()
            settle()

            assertEquals(listOf("SCREEN_RECORDING"), repository.integrityViolationCalls.map { it.first })
            assertSurvived(vm)
        }

    @Test
    fun `an E-310002 from an integrity-violation report ends the attempt and drops the answers`() =
        harness.runnerTest {
            repository.integrityViolationAnswer = {
                Resource.Error(attemptGone(CbtErrors::integrityViolationErrorMessage))
            }

            val vm = loadedRunner()
            vm.onScreenRecordingDetected()
            settle()

            assertTornDown(vm)
        }

    // ---- the three lost-access refusals, which say something else but end the same way ----------

    @Test
    fun `a lost roster place ends the attempt with its own wording, not the reset one`() =
        harness.runnerTest {
            val message = CbtErrors.microphoneStateErrorMessage(403, errorBody(CbtErrors.EXAM_GONE_CODE))
            repository.micStateAnswer = { Resource.Error(message) }

            val vm = loadedRunner()
            val effect = record(vm.effect).filterIsInstance<ExamRunnerEffect.AttemptUnreachable>().single()

            assertTrue(message.startsWith(CbtErrors.ATTEMPT_ACCESS_LOST))
            assertEquals(
                "a reset and a lost roster place must not read as the same event",
                message,
                effect.message,
            )
            assertTrue(vm.uiState.value.attemptUnreachable)
        }

    // ---- the load path, and what happens after ---------------------------------------------------

    @Test
    fun `a reset attempt is routed out on load rather than parked on a retryable error`() =
        harness.runnerTest {
            repository.attemptAnswer = {
                Resource.Error(attemptGone(CbtErrors::examAttemptErrorMessage))
            }

            val vm = harness.started()
            val effects = record(vm.effect)
            settle()

            assertTrue(vm.uiState.value.attemptUnreachable)
            assertEquals(1, effects.filterIsInstance<ExamRunnerEffect.AttemptUnreachable>().size)
        }

    @Test
    fun `the exam page the student lands on is told which exam and which status to open`() =
        harness.runnerTest {
            repository.micStateAnswer = { Resource.Error(attemptGone(CbtErrors::microphoneStateErrorMessage)) }

            val vm = loadedRunner()
            val effect = record(vm.effect).filterIsInstance<ExamRunnerEffect.AttemptUnreachable>().single()

            assertEquals("exam-1", effect.examId)
            // The status comes from the exam-detail fetch the runner makes alongside the attempt,
            // so the detail screen opens on the right one rather than on the ONGOING default.
            assertEquals(vm.uiState.value.displayStatus, effect.displayStatus)
        }

    @Test
    fun `retry is a no-op once the attempt is unreachable — refetching can only fail the same way`() =
        harness.runnerTest {
            repository.micStateAnswer = { Resource.Error(attemptGone(CbtErrors::microphoneStateErrorMessage)) }

            val vm = loadedRunner()
            val readsSoFar = repository.attemptCalls.size

            vm.retry()
            settle()

            assertEquals(readsSoFar, repository.attemptCalls.size)
        }

    @Test
    fun `a second terminal refusal does not fire a second routing effect`() = harness.runnerTest {
        repository.cameraFrameAnswer = { Resource.Error(attemptGone(CbtErrors::cameraFrameErrorMessage)) }

        val vm = loadedRunner()
        val effects = record(vm.effect)
        vm.onCameraFrameCaptured(ByteArray(1))
        settle()
        vm.onCameraFrameCaptured(ByteArray(1))
        settle()

        assertEquals(1, effects.filterIsInstance<ExamRunnerEffect.AttemptUnreachable>().size)
    }

    @Test
    fun `an autosave refused as unreachable leaves no save error behind for a reschedule`() =
        harness.runnerTest {
            val vm = loadedRunner()
            repository.saveAnswer = { Resource.Error(attemptGone(CbtErrors::saveAnswersErrorMessage)) }

            vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
            settleAfter(800)
            val savesSoFar = repository.saveCalls.size
            settleAfter(60_000)

            assertTrue(vm.uiState.value.attemptUnreachable)
            assertEquals(null, vm.uiState.value.saveError)
            assertFalse(vm.uiState.value.isSaving)
            assertEquals("nothing may be rescheduled into an attempt that is gone", savesSoFar, repository.saveCalls.size)
        }

    @Test
    fun `a submit refused as unreachable routes back to the exam page instead of to the result`() =
        harness.runnerTest {
            val vm = loadedRunner()
            repository.submitAnswer = { Resource.Error(attemptGone(CbtErrors::submitErrorMessage)) }
            val effects = record(vm.effect)

            vm.submit()
            settle()

            assertTrue(vm.uiState.value.attemptUnreachable)
            assertFalse(vm.uiState.value.isSubmitted)
            assertEquals(null, vm.uiState.value.submitError)
            assertEquals(1, effects.filterIsInstance<ExamRunnerEffect.AttemptUnreachable>().size)
            assertTrue(effects.filterIsInstance<ExamRunnerEffect.NavigateToResult>().isEmpty())
        }

    @Test
    fun `an app-switch report refused as unreachable ends the attempt as well`() = harness.runnerTest {
        val vm = loadedRunner()
        repository.appSwitchAnswer = { Resource.Error(attemptGone(CbtErrors::appSwitchErrorMessage)) }

        vm.onAppBackgrounded()
        settle()

        assertTrue(vm.uiState.value.attemptUnreachable)
    }

    // ---- helpers ---------------------------------------------------------------------------------

    /**
     * An IN_PROGRESS attempt with one answered question, a fix to report and monitoring wired up —
     * everything a teardown could take away, so that "untouched" and "torn down" are both visible.
     */
    private fun TestScope.loadedRunner(): ExamRunnerViewModel {
        harness.locationAnswer = { ExamLocation(latitude = -0.5, longitude = 117.1) }
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(
                    questions = listOf(question(id = "q-1")),
                    answers = mapOf("q-1" to AnswerResponse.SingleChoice("opt-b")),
                ),
            )
        }
        val vm = harness.started()
        settle()
        return vm
    }

    private fun TestScope.assertSurvived(vm: ExamRunnerViewModel) {
        assertFalse("a signal that was never authoritative must not end the exam", vm.uiState.value.attemptUnreachable)
        assertEquals(
            mapOf("q-1" to AnswerResponse.SingleChoice("opt-b")),
            vm.uiState.value.answers,
        )
        assertFalse(vm.uiState.value.isLocked)

        val micBefore = repository.micStateCalls.size
        val locationBefore = repository.locationReportCalls.size
        settleAfter(300_000)
        assertTrue("the mic poll must keep ticking", repository.micStateCalls.size > micBefore)
        assertTrue(
            "the location report must keep ticking",
            repository.locationReportCalls.size > locationBefore,
        )

        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY)))
        settle()
        assertTrue(
            "the integrity monitor must still be watching",
            repository.integrityViolationCalls.any { it.first == "EXTERNAL_DISPLAY" },
        )

        val savesBefore = repository.saveCalls.size
        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)
        assertTrue("the autosave loop must still fire", repository.saveCalls.size > savesBefore)
    }

    private fun TestScope.assertTornDown(vm: ExamRunnerViewModel) {
        assertTrue(vm.uiState.value.attemptUnreachable)
        assertEquals(
            "the local answers go with the attempt they belonged to",
            emptyMap<String, AnswerResponse>(),
            vm.uiState.value.answers,
        )
        assertTrue(vm.uiState.value.isLocked)
        assertFalse("there is no attempt left to submit to", vm.uiState.value.canFinish)

        val effect = record(vm.effect).filterIsInstance<ExamRunnerEffect.AttemptUnreachable>().single()
        assertEquals("exam-1", effect.examId)
        assertTrue(CbtErrors.isAttemptUnreachable(effect.message))

        val micBefore = repository.micStateCalls.size
        val locationBefore = repository.locationReportCalls.size
        settleAfter(600_000)
        assertEquals("the mic poll must have stopped", micBefore, repository.micStateCalls.size)
        assertEquals(
            "the location report must have stopped",
            locationBefore,
            repository.locationReportCalls.size,
        )

        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY)))
        settle()
        assertTrue(
            "the integrity monitor must have stopped",
            repository.integrityViolationCalls.none { it.first == "EXTERNAL_DISPLAY" },
        )
    }
}
