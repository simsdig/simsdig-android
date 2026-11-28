package com.android.feature.cbt.ui.examproof

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.FakeCbtRepository
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.question
import com.android.feature.cbt.silenceAndroidLog
import com.android.feature.cbt.ui.util.ExamDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class ExamProofViewModelTest {

    private val repository = FakeCbtRepository()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun started() = ExamProofViewModel(
        getExamAttempt = GetExamAttemptUseCase(repository),
        getExamDetail = GetExamDetailUseCase(repository),
    ).also { it.start("exam-1", "attempt-1") }

    private val startedAt = LocalDateTime.of(2026, 7, 21, 8, 5)
    private val submittedAt = LocalDateTime.of(2026, 7, 21, 9, 45)

    private fun submitted(status: ExamAttemptStatus = ExamAttemptStatus.SUBMITTED) = examAttemptDetail(
        attemptId = "0b1c2d3e-aaaa-bbbb-cccc-1234567890ab",
        status = status,
        questions = listOf(question(id = "q-1"), question(id = "q-2"), question(id = "q-3")),
        answers = mapOf(
            "q-1" to AnswerResponse.SingleChoice("opt-b"),
            "q-2" to AnswerResponse.SingleChoice(null),
        ),
        participantName = "Siti Aminah",
        participantNisn = "0012345678",
        startedAt = startedAt,
        submittedAt = submittedAt,
    )

    @Test
    fun `the proof is built from the attempt and the exam, never from the phone`() = runTest {
        repository.attemptAnswer = { Resource.Success(submitted()) }

        val vm = started()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.proofAvailable)
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals("Ulangan Harian Matematika", state.examTitle)
        assertEquals("Siti Aminah", state.studentName)
        assertEquals("0012345678", state.nisn)
        assertEquals("21 Juli 2026, 08:05", ExamDateUtils.proofDateTime(state.startedAt!!))
        assertEquals("21 Juli 2026, 09:45", ExamDateUtils.proofDateTime(state.submittedAt!!))
        assertEquals(1, state.answeredCount)
        assertEquals(3, state.questionCount)
        assertEquals("5678-90AB", state.proofCode)
    }

    @Test
    fun `a graded attempt also gets a proof, and a missing NISN stays null`() = runTest {
        repository.attemptAnswer = {
            Resource.Success(submitted(ExamAttemptStatus.GRADED).copy(participantNisn = null, submittedAt = null))
        }

        val vm = started()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.proofAvailable)
        assertNull(vm.uiState.value.nisn)
        assertNull(vm.uiState.value.submittedAt)
    }

    @Test
    fun `a failed attempt fetch is an error, and retry reloads only what failed`() = runTest {
        repository.attemptAnswer = { Resource.Error("Terjadi kesalahan server") }

        val vm = started()
        advanceUntilIdle()

        assertEquals("Terjadi kesalahan server", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.proofAvailable)

        repository.attemptAnswer = { Resource.Success(submitted()) }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.proofAvailable)
        assertEquals(2, repository.attemptCalls.size)
        assertEquals(1, repository.examDetailCalls.size)
    }

    @Test
    fun `a failed exam fetch still shows the proof, with the title as a dash`() = runTest {
        repository.attemptAnswer = { Resource.Success(submitted()) }
        repository.examDetailAnswer = { Resource.Error("Gagal memuat ujian") }

        val vm = started()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.error)
        assertFalse(state.isLoading)
        assertTrue(state.proofAvailable)
        assertNull(state.examTitle)
        assertEquals("Gagal memuat ujian", state.examError)
    }

    @Test
    fun `a running attempt has no proof`() = runTest {
        repository.attemptAnswer = { Resource.Success(submitted(ExamAttemptStatus.IN_PROGRESS)) }

        val vm = started()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.proofAvailable)
        assertTrue(vm.uiState.value.proofUnavailable)
        assertFalse(vm.uiState.value.lockedOut)
    }

    @Test
    fun `a locked attempt never shows a proof and is handed to the locked screen`() = runTest {
        repository.attemptAnswer = { Resource.Success(submitted(ExamAttemptStatus.LOCKED)) }

        val vm = started()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.lockedOut)
        assertFalse(state.proofAvailable)
        assertFalse(state.proofUnavailable)
        assertTrue(state.isLoading)
    }

    @Test
    fun `a reset attempt is marked unreachable and retry does nothing`() = runTest {
        val gone = CbtErrors.examAttemptErrorMessage(404, errorBody(CbtErrors.ATTEMPT_GONE_CODE))
        repository.attemptAnswer = { Resource.Error(gone) }

        val vm = started()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.attemptUnreachable)
        vm.retry()
        advanceUntilIdle()
        assertEquals(1, repository.attemptCalls.size)
    }

    @Test
    fun `both fetches run once however many times the screen starts`() = runTest {
        val vm = started()
        vm.start("exam-1", "attempt-1")
        advanceUntilIdle()

        assertEquals(listOf("attempt-1"), repository.attemptCalls)
        assertEquals(listOf("exam-1"), repository.examDetailCalls)
    }

    @Test
    fun `the proof code is the last eight characters in two groups`() {
        assertEquals("5678-90AB", proofCodeOf("0b1c2d3e-aaaa-bbbb-cccc-1234567890ab"))
        assertEquals("ABCD-EFGH", proofCodeOf("abcdefgh"))
        assertEquals("AB1", proofCodeOf("ab1"))
        assertEquals("", proofCodeOf(""))
    }
}
