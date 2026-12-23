package com.android.feature.cbt.ui.examrunner

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.QuestionType
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.orderingQuestion
import com.android.feature.cbt.question
import com.android.feature.cbt.record
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
import com.android.feature.cbt.submitResult
import com.android.core.assessment.location.AssessmentLocation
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

/**
 * Loading an attempt, seeding its answers, autosaving them and handing them in.
 *
 * Every test here runs through `harness.runnerTest`, not `runTest`, and none of them calls
 * `advanceUntilIdle()`. A successfully loaded IN_PROGRESS attempt starts a 5-minute location report,
 * and a leave that failed to send arms a 30-second resend, both loops inside `viewModelScope` — a
 * scope `runTest` does not own but whose delays land on the scheduler it drains at the end. Draining a loop that
 * reschedules itself never finishes.
 *
 * The fixtures default to `deadline = null` for the same family of reasons: the countdown compares
 * against `LocalDateTime.now()`, which is wall clock, so advancing virtual time by an hour never
 * walks it to the deadline. The one countdown test seeds a deadline already in the past, which is
 * the branch worth pinning anyway — the auto-submit.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerViewModelTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- start and load ------------------------------------------------------------------------

    @Test
    fun `the attempt is read once however many times the screen starts it`() = harness.runnerTest {
        val vm = harness.started()
        vm.start("exam-1", "attempt-1")
        vm.start("exam-1", "attempt-1")
        settle()

        assertEquals(listOf("attempt-1"), repository.attemptCalls)
        assertEquals(listOf("exam-1"), repository.examDetailCalls)
    }

    @Test
    fun `the nav args are on the state before the fetch has answered anything`() = harness.runnerTest {
        repository.attemptInFlight = CompletableDeferred()
        val vm = harness.started()
        settle()

        assertEquals("exam-1", vm.uiState.value.examId)
        assertEquals("attempt-1", vm.uiState.value.attemptId)
        assertTrue(vm.uiState.value.isLoading)
    }

    @Test
    fun `a loaded attempt puts the server's own question order on screen, never re-sorted`() =
        harness.runnerTest {
            repository.attemptAnswer = {
                Resource.Success(
                    examAttemptDetail(
                        questions = listOf(
                            question(id = "q-3", order = 3),
                            question(id = "q-1", order = 1),
                            question(id = "q-2", order = 2),
                        ),
                    ),
                )
            }

            val vm = harness.started()
            settle()

            assertEquals(listOf("q-3", "q-1", "q-2"), vm.uiState.value.questions.map { it.id })
            assertEquals(0, vm.uiState.value.currentIndex)
            assertFalse(vm.uiState.value.isLoading)
            assertNull(vm.uiState.value.error)
        }

    /**
     * ORDERING always has a de facto answer — the order already on screen — so it is seeded from the
     * question's own items rather than left empty, which is the one shape the UI could never render.
     * Every other type starts genuinely empty until the student answers it.
     */
    @Test
    fun `answers are seeded per type, and ORDERING from the question's own items`() =
        harness.runnerTest {
            repository.attemptAnswer = {
                Resource.Success(
                    examAttemptDetail(
                        questions = listOf(
                            question(id = "q-mc"),
                            orderingQuestion(id = "q-order", items = listOf("item-1", "item-2")),
                            question(id = "q-essay", type = QuestionType.ESSAY, options = emptyList()),
                        ),
                    ),
                )
            }

            val vm = harness.started()
            settle()

            assertEquals(
                mapOf(
                    "q-mc" to AnswerResponse.SingleChoice(null),
                    "q-order" to AnswerResponse.Ordering(listOf("item-1", "item-2")),
                    "q-essay" to AnswerResponse.Essay(""),
                ),
                vm.uiState.value.answers,
            )
        }

    @Test
    fun `a previously autosaved answer wins over the empty seed`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(
                    questions = listOf(question(id = "q-mc"), orderingQuestion(id = "q-order")),
                    answers = mapOf(
                        "q-mc" to AnswerResponse.SingleChoice("opt-b"),
                        "q-order" to AnswerResponse.Ordering(listOf("item-2", "item-1")),
                    ),
                ),
            )
        }

        val vm = harness.started()
        settle()

        assertEquals(AnswerResponse.SingleChoice("opt-b"), vm.uiState.value.answers["q-mc"])
        assertEquals(AnswerResponse.Ordering(listOf("item-2", "item-1")), vm.uiState.value.answers["q-order"])
    }

    @Test
    fun `a resumed attempt that is no longer IN_PROGRESS opens read-only`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(status = ExamAttemptStatus.SUBMITTED))
        }

        val vm = harness.started()
        settle()

        assertTrue(vm.uiState.value.isReadOnly)
        assertTrue(vm.uiState.value.isLocked)
        assertFalse(vm.uiState.value.isAppSwitchLocked)
    }

    @Test
    fun `a LOCKED attempt opens read-only and app-switch locked at once`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(status = ExamAttemptStatus.LOCKED, appSwitchCount = 3))
        }

        val vm = harness.started()
        settle()

        assertTrue(vm.uiState.value.isAppSwitchLocked)
        assertEquals(3, vm.uiState.value.appSwitchCount)
        assertFalse("a locked attempt has nothing left to hand in", vm.uiState.value.canFinish)
    }

    /**
     * A read-only attempt is checked at the top of each loop rather than only when it starts, so a
     * resumed SUBMITTED attempt reports nothing at all — not even the one tick a default would cost.
     */
    @Test
    fun `a read-only attempt reports its location exactly zero times`() =
        harness.runnerTest {
            harness.locationAnswer = { AssessmentLocation(latitude = -0.5, longitude = 117.1) }
            repository.attemptAnswer = {
                Resource.Success(examAttemptDetail(status = ExamAttemptStatus.GRADED))
            }

            harness.started()
            settle()
            settleAfter(600_000)

            assertTrue(repository.locationReportCalls.isEmpty())
            assertTrue(repository.appSwitchCalls.isEmpty())
        }

    @Test
    fun `a failed load leaves a retryable error rather than a half-loaded screen`() =
        harness.runnerTest {
            repository.attemptAnswer = { Resource.Error("Masalah koneksi internet") }

            val vm = harness.started()
            settle()

            assertEquals("Masalah koneksi internet", vm.uiState.value.error)
            assertFalse(vm.uiState.value.isLoading)
            assertTrue(vm.uiState.value.questions.isEmpty())

            repository.attemptAnswer = { Resource.Success(examAttemptDetail()) }
            vm.retry()
            settle()

            assertNull(vm.uiState.value.error)
            assertEquals(listOf("q-1"), vm.uiState.value.questions.map { it.id })
        }

    // ---- the exam settings, fetched independently ----------------------------------------------

    @Test
    fun `the exam settings the attempt endpoint doesn't carry arrive from their own fetch`() =
        harness.runnerTest {
            repository.examDetailAnswer = {
                Resource.Success(
                    examDetail(
                        enforceIntegrity = true,
                        appSwitchLimit = 5,
                        displayStatus = ExamDisplayStatus.ONGOING,
                    ),
                )
            }

            val vm = harness.started()
            settle()

            assertTrue(vm.uiState.value.enforceIntegrity)
            assertEquals(5, vm.uiState.value.appSwitchLimit)
        }

    /**
     * A failed settings fetch fails *open*: the lockdown stays disengaged, rather than blocking the
     * exam. The app-switch counting that actually enforces the limit is
     * server-side and unaffected either way.
     */
    @Test
    fun `a failed settings fetch degrades to a plain exam instead of blocking it`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Error("Masalah koneksi internet") }

            val vm = harness.started()
            settle()

            assertFalse(vm.uiState.value.enforceIntegrity)
            assertEquals(0, vm.uiState.value.appSwitchLimit)
            assertNull("a settings failure is not the attempt's error", vm.uiState.value.error)
            assertEquals(listOf("q-1"), vm.uiState.value.questions.map { it.id })
        }

    // ---- autosave ------------------------------------------------------------------------------

    @Test
    fun `an answer is held for the debounce window before it is sent`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-b"))
        settleAfter(799)
        assertTrue("nothing may go out before the window closes", repository.saveCalls.isEmpty())

        settleAfter(1)
        assertEquals(1, repository.saveCalls.size)
    }

    @Test
    fun `only the ids the student actually touched are sent`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.selectAnswer("q-2", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)

        assertEquals(
            listOf(mapOf("q-2" to AnswerResponse.SingleChoice("opt-a"))),
            repository.saveCalls,
        )
    }

    @Test
    fun `several edits inside one window are sent as one batch`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(400)
        vm.selectAnswer("q-2", AnswerResponse.SingleChoice("opt-b"))
        settleAfter(800)

        assertEquals(1, repository.saveCalls.size)
        assertEquals(setOf("q-1", "q-2"), repository.saveCalls.single().keys)
    }

    /**
     * Only ids whose value has not changed since the payload was snapshotted are dropped — anything
     * edited while the request was in flight stays dirty and is sent again by the follow-up cycle,
     * which fires without needing another edit to trigger it.
     */
    @Test
    fun `an answer changed mid-flight stays dirty and is sent again`() = harness.runnerTest {
        val vm = threeQuestionRunner()
        repository.saveInFlight = CompletableDeferred()

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)
        assertEquals(1, repository.saveCalls.size)

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-b"))
        settle()
        repository.saveInFlight!!.complete(Unit)
        settleAfter(800)

        assertEquals(
            listOf(
                mapOf("q-1" to AnswerResponse.SingleChoice("opt-a")),
                mapOf("q-1" to AnswerResponse.SingleChoice("opt-b")),
            ),
            repository.saveCalls,
        )
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun `an answer that did not change while in flight is not sent twice`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)
        settleAfter(4_000)

        assertEquals(1, repository.saveCalls.size)
    }

    @Test
    fun `moving to another question flushes what is dirty without waiting for the window`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()

            vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
            vm.nextQuestion()
            settle()

            assertEquals(1, repository.saveCalls.size)
            assertEquals(1, vm.uiState.value.currentIndex)
        }

    @Test
    fun `moving with nothing dirty sends nothing`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.nextQuestion()
        vm.previousQuestion()
        settle()
        settleAfter(2_000)

        assertTrue(repository.saveCalls.isEmpty())
        assertEquals(0, vm.uiState.value.currentIndex)
    }

    @Test
    fun `an index outside the paper leaves the current question where it was`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.goToQuestion(99)
        vm.previousQuestion()
        settle()

        assertEquals(0, vm.uiState.value.currentIndex)
    }

    @Test
    fun `a transient autosave failure is surfaced but keeps the loop alive`() = harness.runnerTest {
        val vm = threeQuestionRunner()
        repository.saveAnswer = { attempt ->
            if (attempt == 1) Resource.Error("Masalah koneksi internet") else Resource.Success(emptySet())
        }

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)

        assertEquals("Masalah koneksi internet", vm.uiState.value.saveError)
        assertFalse(vm.uiState.value.autosaveBlocked)

        // The failed id is still dirty, so the follow-up cycle picks it up on its own.
        settleAfter(800)
        assertEquals(2, repository.saveCalls.size)
        assertNull(vm.uiState.value.saveError)
    }

    /**
     * `ATTEMPT_CLOSED` is the one autosave failure that is terminal: the attempt is already
     * SUBMITTED/GRADED, or past `dueAt` plus the 30-second grace. Rescheduling into it would retry
     * a 400 forever, so the loop stops — and "Selesai Ujian" stays available so the student is not
     * stranded with unsent work.
     */
    @Test
    fun `a closed attempt blocks autosave for good and stops the reschedule`() = harness.runnerTest {
        val vm = threeQuestionRunner()
        repository.saveAnswer = { Resource.Error(CbtErrors.ATTEMPT_CLOSED) }

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)

        assertTrue(vm.uiState.value.autosaveBlocked)
        assertEquals(1, repository.saveCalls.size)

        settleAfter(60_000)
        assertEquals("the loop must not reschedule into a closed attempt", 1, repository.saveCalls.size)
        assertTrue("handing in is still allowed", vm.uiState.value.canFinish)
    }

    @Test
    fun `a blocked autosave locks the paper, so a further edit is not even recorded`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()
            repository.saveAnswer = { Resource.Error(CbtErrors.ATTEMPT_CLOSED) }

            vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
            settleAfter(800)
            vm.selectAnswer("q-2", AnswerResponse.SingleChoice("opt-b"))
            settleAfter(800)

            assertEquals(AnswerResponse.SingleChoice(null), vm.uiState.value.answers["q-2"])
            assertEquals(1, repository.saveCalls.size)
        }

    @Test
    fun `the saving flag is up only while the request is actually in flight`() = harness.runnerTest {
        val vm = threeQuestionRunner()
        repository.saveInFlight = CompletableDeferred()

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)
        assertTrue(vm.uiState.value.isSaving)

        repository.saveInFlight!!.complete(Unit)
        settle()
        assertFalse(vm.uiState.value.isSaving)
    }

    /** The runner draws both questions in the same field, which used to keep the text of the one before. */
    @Test
    fun `two numeric questions each keep their own text, a number or not yet`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(
                    questions = listOf("q-1", "q-2").map {
                        question(id = it, type = QuestionType.NUMERIC, options = emptyList())
                    },
                ),
            )
        }
        val vm = harness.started()
        settle()

        fun shown() = with(vm.uiState.value) { answers.getValue(currentQuestion!!.id) as AnswerResponse.Numeric }.text

        vm.selectAnswer("q-1", AnswerResponse.Numeric("-"))
        vm.nextQuestion()
        settle()
        assertEquals("", shown())

        vm.selectAnswer("q-2", AnswerResponse.Numeric("1.250.000"))
        vm.previousQuestion()
        settle()
        assertEquals("-", shown())

        vm.nextQuestion()
        settle()
        assertEquals("1.250.000", shown())
        assertEquals(1, vm.uiState.value.answeredCount)
    }

    // ---- submit --------------------------------------------------------------------------------

    @Test
    fun `two taps on hand-in issue one submit`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.submit()
        vm.submit()
        settle()

        assertEquals(listOf("attempt-1"), repository.submitCalls)
        assertTrue(vm.uiState.value.isSubmitted)
    }

    @Test
    fun `submitting again after it already succeeded is refused before any request`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()

            vm.submit()
            settle()
            vm.submit()
            settle()

            assertEquals(1, repository.submitCalls.size)
        }

    @Test
    fun `a hand-in flushes what is still dirty before it finalizes`() = harness.runnerTest {
        val vm = threeQuestionRunner()

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        vm.submit()
        settle()

        assertEquals(1, repository.saveCalls.size)
        assertEquals(setOf("q-1"), repository.saveCalls.single().keys)
        assertEquals(1, repository.submitCalls.size)
    }

    @Test
    fun `a hand-in whose final save failed is not finalized, and a retry sends both`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()
            repository.saveAnswer = { attempt ->
                if (attempt == 1) Resource.Error("Masalah koneksi internet") else Resource.Success(emptySet())
            }
            val effects = record(vm.effect)

            vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
            vm.submit()
            settle()

            assertTrue("the paper must not be finalized over an unsaved answer", repository.submitCalls.isEmpty())
            assertFalse(vm.uiState.value.isSubmitting)
            assertFalse(vm.uiState.value.isSubmitted)
            assertEquals(
                "Ada jawaban yang belum tersimpan. Periksa koneksi internet, lalu coba lagi.",
                vm.uiState.value.submitError,
            )
            assertTrue(effects.isEmpty())

            vm.submit()
            settle()

            assertEquals(2, repository.saveCalls.size)
            assertEquals(setOf("q-1"), repository.saveCalls.last().keys)
            assertEquals(1, repository.submitCalls.size)
            assertTrue(vm.uiState.value.isSubmitted)
        }

    @Test
    fun `a hand-in waits for an autosave already in flight instead of racing it`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()
            repository.saveInFlight = CompletableDeferred()

            vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
            settleAfter(800)
            vm.submit()
            settle()

            assertEquals("no second PATCH while the first is in flight", 1, repository.saveCalls.size)
            assertTrue("no finalize before the in-flight save answers", repository.submitCalls.isEmpty())

            repository.saveInFlight!!.complete(Unit)
            settle()

            assertEquals(1, repository.saveCalls.size)
            assertEquals(1, repository.submitCalls.size)
        }

    @Test
    fun `a closed attempt still hands in what it has, since the dirty answers can never be saved`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()
            repository.saveAnswer = { Resource.Error(CbtErrors.ATTEMPT_CLOSED) }

            vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
            settleAfter(800)
            vm.submit()
            settle()

            assertEquals(1, repository.submitCalls.size)
            assertTrue(vm.uiState.value.isSubmitted)
        }

    @Test
    fun `a successful hand-in navigates to the result and stops every loop`() = harness.runnerTest {
        harness.locationAnswer = { AssessmentLocation(latitude = -0.5, longitude = 117.1) }
        val vm = threeQuestionRunner()
        val effects = record(vm.effect)

        vm.submit()
        settle()

        assertEquals(
            listOf(ExamRunnerEffect.NavigateToProof("exam-1", "attempt-1")),
            effects,
        )
        assertTrue(vm.uiState.value.isSubmitted)
        assertFalse(vm.uiState.value.isSubmitting)

        val reportsSoFar = repository.locationReportCalls.size
        settleAfter(600_000)
        assertEquals(reportsSoFar, repository.locationReportCalls.size)
    }

    /**
     * Already SUBMITTED/GRADED server-side — a race, or a previous session that already finished it.
     * The end state the student asked for is already true, so this is a success with a different
     * cause, not a failure to show them.
     */
    @Test
    fun `a hand-in refused because the attempt is closed still ends as submitted`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()
            repository.submitAnswer = { Resource.Error(CbtErrors.ATTEMPT_CLOSED) }
            val effects = record(vm.effect)

            vm.submit()
            settle()

            assertTrue(vm.uiState.value.isSubmitted)
            assertFalse(vm.uiState.value.isSubmitting)
            assertNull(vm.uiState.value.submitError)
            assertEquals(
                listOf(ExamRunnerEffect.NavigateToProof("exam-1", "attempt-1")),
                effects,
            )
        }

    @Test
    fun `a hand-in that merely failed leaves the student on the paper with a retry`() =
        harness.runnerTest {
            val vm = threeQuestionRunner()
            repository.submitAnswer = { Resource.Error("Terjadi kesalahan server") }
            val effects = record(vm.effect)

            vm.submit()
            settle()

            assertEquals("Terjadi kesalahan server", vm.uiState.value.submitError)
            assertFalse(vm.uiState.value.isSubmitted)
            assertFalse(vm.uiState.value.isSubmitting)
            assertTrue(effects.isEmpty())

            repository.submitAnswer = { Resource.Success(submitResult()) }
            vm.submit()
            settle()

            assertTrue(vm.uiState.value.isSubmitted)
            assertEquals(2, repository.submitCalls.size)
        }

    @Test
    fun `the submit result is taken from the server rather than assumed`() = harness.runnerTest {
        val vm = threeQuestionRunner()
        repository.submitAnswer = {
            Resource.Success(ExamAttemptSubmitResult("attempt-1", ExamAttemptStatus.GRADED))
        }

        vm.submit()
        settle()

        assertTrue(vm.uiState.value.isSubmitted)
    }

    // ---- the countdown -------------------------------------------------------------------------

    /**
     * A deadline already behind the wall clock takes the `remaining <= 0` branch on its very first
     * iteration: the timer stops at zero and the attempt is finalized where it stands. The server
     * enforces `dueAt` as a hard wall regardless — this is what keeps a student who let the clock
     * run out from being stranded IN_PROGRESS forever, which is what the 30-second grace window on
     * both endpoints exists for.
     */
    @Test
    fun `a deadline already past finalizes the attempt instead of counting down`() =
        harness.runnerTest {
            repository.attemptAnswer = {
                Resource.Success(examAttemptDetail(deadline = LocalDateTime.now().minusMinutes(5)))
            }

            val vm = harness.started()
            settle()

            assertTrue(vm.uiState.value.isTimeUp)
            assertEquals(0L, vm.uiState.value.remainingSeconds)
            assertEquals(1, repository.submitCalls.size)
            assertTrue(vm.uiState.value.isSubmitted)
        }

    @Test
    fun `a phone clock running fast does not end the exam before Core's deadline`() =
        harness.runnerTest {
            harness.serverClock.onServerTime(System.currentTimeMillis() - 10 * 60_000L)
            repository.attemptAnswer = {
                Resource.Success(examAttemptDetail(deadline = LocalDateTime.now().minusMinutes(5)))
            }

            val vm = harness.started()
            settle()

            assertFalse(vm.uiState.value.isTimeUp)
            assertTrue(repository.submitCalls.isEmpty())
            assertTrue((vm.uiState.value.remainingSeconds ?: 0) in 290L..300L)
        }

    @Test
    fun `a phone clock running slow still ends the exam at Core's deadline`() = harness.runnerTest {
        harness.serverClock.onServerTime(System.currentTimeMillis() + 10 * 60_000L)
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(deadline = LocalDateTime.now().plusMinutes(5)))
        }

        val vm = harness.started()
        settle()

        assertTrue(vm.uiState.value.isTimeUp)
        assertEquals(1, repository.submitCalls.size)
    }

    @Test
    fun `an unscheduled attempt starts no countdown at all`() = harness.runnerTest {
        val vm = harness.started()
        settle()

        assertNull(vm.uiState.value.remainingSeconds)
        assertNull(vm.uiState.value.totalSeconds)
        assertFalse(vm.uiState.value.isTimeUp)
        assertTrue(vm.uiState.value.isUnscheduled)
    }

    @Test
    fun `a live deadline seeds the ring's denominator on its first tick`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(deadline = LocalDateTime.now().plusMinutes(30)))
        }

        val vm = harness.started()
        settle()

        val remaining = vm.uiState.value.remainingSeconds!!
        assertTrue("about half an hour, give or take the test's own runtime", remaining in 1750L..1800L)
        assertEquals(remaining, vm.uiState.value.totalSeconds)
        assertFalse(vm.uiState.value.isTimeUp)
        assertEquals(1f, vm.uiState.value.timerFraction!!, 0.0001f)
    }

    // ---- the lock tier the system actually granted ---------------------------------------------

    @Test
    fun `the lock tier is recorded once and ignored when it repeats`() = harness.runnerTest {
        val vm = harness.started()
        settle()

        assertEquals(ExamLockTier.NONE, vm.uiState.value.lockTier)

        vm.onLockTierChanged(ExamLockTier.PINNED)
        assertEquals(ExamLockTier.PINNED, vm.uiState.value.lockTier)

        vm.onLockTierChanged(ExamLockTier.PINNED)
        vm.onLockTierChanged(ExamLockTier.LOCKED)
        assertEquals(ExamLockTier.LOCKED, vm.uiState.value.lockTier)
    }

    /**
     * A three-question IN_PROGRESS attempt with no deadline, already loaded — the fixture
     * everything but the countdown is written against.
     */
    private fun TestScope.threeQuestionRunner(): ExamRunnerViewModel {
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(
                    questions = listOf(question(id = "q-1"), question(id = "q-2"), question(id = "q-3")),
                ),
            )
        }
        val vm = harness.started()
        settle()
        return vm
    }
}
