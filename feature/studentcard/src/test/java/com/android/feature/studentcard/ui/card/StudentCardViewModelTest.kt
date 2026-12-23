package com.android.feature.studentcard.ui.card

import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardOutcome
import com.android.feature.studentcard.domain.model.StudentCardRefusal
import com.android.feature.studentcard.domain.model.StudentCardStatus
import com.android.feature.studentcard.domain.repository.StudentCardRepository
import com.android.feature.studentcard.domain.usecase.GetStudentCardEligibilityUseCase
import com.android.feature.studentcard.domain.usecase.GetStudentCardUseCase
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StudentCardViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeStudentCardRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = StudentCardViewModel(
        getEligibility = GetStudentCardEligibilityUseCase(repository),
        getCard = GetStudentCardUseCase(repository),
    )

    @Test
    fun `an eligible student gets both sides of the card and the download action`() = runTest {
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(status = StudentCardStatus.READY, eligible = true),
        )
        repository.card = StudentCardOutcome.Success(document())

        val state = viewModel().let { advanceUntilIdle(); it.uiState.value }

        assertFalse(state.isLoading)
        assertNotNull(state.card)
        assertTrue(state.canDownload)
        assertEquals("Siap", state.statusLabel)
        assertTrue(state.blockers.isEmpty())
        assertFalse(state.showProfileAction)
        assertFalse(state.showRetryAction)
    }

    @Test
    fun `an ineligible student sees what is missing and no download action`() = runTest {
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(
                status = StudentCardStatus.INCOMPLETE,
                eligible = false,
                missingFieldCount = 1,
            ),
        )

        val state = viewModel().let { advanceUntilIdle(); it.uiState.value }

        assertNull(state.card)
        assertFalse(state.canDownload)
        assertEquals(listOf("1 isian profil masih kosong"), state.blockers)
        assertTrue(state.showProfileAction)
        assertEquals("Belum lengkap", state.statusLabel)
    }

    @Test
    fun `a locked card is never fetched`() = runTest {
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(status = StudentCardStatus.INCOMPLETE, eligible = false),
        )

        viewModel().also { advanceUntilIdle() }

        assertEquals(0, repository.cardCalls)
    }

    @Test
    fun `a former student still gets a card, stamped by the server`() = runTest {
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(status = StudentCardStatus.FORMER_STUDENT, eligible = true),
        )
        repository.card = StudentCardOutcome.Success(document())

        val state = viewModel().let { advanceUntilIdle(); it.uiState.value }

        assertNotNull(state.card)
        assertTrue(state.canDownload)
        assertEquals("Tidak Berlaku", state.statusLabel)
    }

    @Test
    fun `an unreadable status draws no badge and still shows the card`() = runTest {
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(status = StudentCardStatus.UNKNOWN, eligible = true),
        )
        repository.card = StudentCardOutcome.Success(document())

        val state = viewModel().let { advanceUntilIdle(); it.uiState.value }

        assertNull(state.statusLabel)
        assertNotNull(state.card)
        assertTrue(state.blockers.isEmpty())
    }

    @Test
    fun `a refusal on the PDF is rendered as the servers own explanation`() = runTest {
        // The letterhead refusals (Core CR-798) arrive here, not on the eligibility read, and the
        // screen has to state them rather than fall back to a generic error.
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(status = StudentCardStatus.READY, eligible = true),
        )
        repository.card = StudentCardOutcome.Refused(
            StudentCardRefusal(
                code = "E-570009",
                message = "Kop surat belum lengkap: logo instansi masih kosong (E-570009)",
            ),
        )

        val state = viewModel().let { advanceUntilIdle(); it.uiState.value }

        assertFalse(state.isLoading)
        assertNull(state.card)
        assertTrue(state.blockers.isEmpty())
        assertEquals("Kop surat belum lengkap: logo instansi masih kosong (E-570009)", state.refusal?.message)
        assertFalse(state.showProfileAction)
        assertFalse(state.showRetryAction)
    }

    @Test
    fun `a dropped connection offers to try again`() = runTest {
        repository.eligibility = StudentCardOutcome.Refused(
            StudentCardRefusal(message = "Tidak ada koneksi.", retryable = true),
        )

        val state = viewModel().let { advanceUntilIdle(); it.uiState.value }

        assertTrue(state.showRetryAction)
        assertFalse(state.showProfileAction)
    }

    @Test
    fun `retrying re-reads both the verdict and the card`() = runTest {
        repository.eligibility = StudentCardOutcome.Success(
            StudentCardEligibility(status = StudentCardStatus.READY, eligible = true),
        )
        repository.card = StudentCardOutcome.Success(document())

        val vm = viewModel()
        advanceUntilIdle()
        vm.onRetry()
        advanceUntilIdle()

        assertEquals(2, repository.eligibilityCalls)
        assertEquals(2, repository.cardCalls)
    }

    private fun document() = StudentCardDocument(bytes = byteArrayOf(1, 2, 3), fileName = "kartu-pelajar.pdf")

    private class FakeStudentCardRepository : StudentCardRepository {
        var eligibility: StudentCardOutcome<StudentCardEligibility> =
            StudentCardOutcome.Success(StudentCardEligibility(StudentCardStatus.UNKNOWN, eligible = false))
        var card: StudentCardOutcome<StudentCardDocument> =
            StudentCardOutcome.Refused(StudentCardRefusal(message = "not stubbed"))

        var eligibilityCalls = 0
        var cardCalls = 0

        override suspend fun getEligibility(): StudentCardOutcome<StudentCardEligibility> {
            eligibilityCalls++
            return eligibility
        }

        override suspend fun getCard(): StudentCardOutcome<StudentCardDocument> {
            cardCalls++
            return card
        }
    }
}
