package com.android.feature.letter.ui.outgoing.detail

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.feature.letter.FakeOutgoingLetterRepository
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.usecase.outgoing.DecideOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingLetterUseCase
import com.android.feature.letter.domain.usecase.outgoing.ReviewOutgoingLetterUseCase
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.outgoingCan
import com.android.feature.letter.outgoingDetail
import com.android.feature.letter.outgoingVersion
import com.android.feature.letter.domain.model.outgoing.VersionReason
import com.android.feature.letter.record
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

@OptIn(ExperimentalCoroutinesApi::class)
class OutgoingLetterDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeOutgoingLetterRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = OutgoingLetterDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(LetterRoutes.OUTGOING_LETTER_ID_ARG to "ol-1")),
        getOutgoingLetter = GetOutgoingLetterUseCase(repository),
        reviewOutgoingLetter = ReviewOutgoingLetterUseCase(repository),
        decideOutgoingLetter = DecideOutgoingLetterUseCase(repository),
    )

    private fun asCoordinator() {
        repository.detailAnswer = { Resource.Success(outgoingDetail(can = outgoingCan(review = true))) }
    }

    private fun asPrincipal() {
        repository.detailAnswer = {
            Resource.Success(outgoingDetail(status = OutgoingLetterStatus.AWAITING_APPROVAL, can = outgoingCan(decide = true)))
        }
    }

    private val noteRequired = OutgoingLetterDetailEffect.ShowToast("Catatan wajib diisi")

    @Test
    fun `the detail loads once on creation by the id in the route`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("ol-1"), repository.loads)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("ol-1", vm.uiState.value.detail?.id)
    }

    @Test
    fun `the coordinator is offered Teruskan and Kembalikan`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(OutgoingAction.FORWARD, OutgoingAction.RETURN), vm.uiState.value.actions)
    }

    @Test
    fun `the principal is offered Setujui, Kembalikan and Tolak`() = runTest(dispatcher) {
        asPrincipal()
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(OutgoingAction.APPROVE, OutgoingAction.RETURN, OutgoingAction.REJECT), vm.uiState.value.actions)
    }

    @Test
    fun `a letter with neither can flag offers nothing`() = runTest(dispatcher) {
        repository.detailAnswer = { Resource.Success(outgoingDetail(can = outgoingCan())) }
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.actions.isEmpty())
    }

    @Test
    fun `an action the letter does not offer never opens its sheet`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()

        vm.onActionClick(OutgoingAction.APPROVE)
        vm.onActionClick(OutgoingAction.REJECT)
        assertNull(vm.uiState.value.sheet)

        vm.onActionClick(OutgoingAction.FORWARD)
        assertEquals(OutgoingAction.FORWARD, vm.uiState.value.sheet)
        vm.onDismissSheet()
        assertNull(vm.uiState.value.sheet)
    }

    @Test
    fun `submitting with no sheet open does nothing`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()

        vm.submit("catatan")
        advanceUntilIdle()

        assertTrue(repository.reviews.isEmpty() && repository.decisions.isEmpty())
    }

    @Test
    fun `a blank note on Kembalikan is refused with a toast and never reaches the service`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        vm.onActionClick(OutgoingAction.RETURN)

        vm.submit("   ")
        advanceUntilIdle()

        assertEquals(listOf<OutgoingLetterDetailEffect>(noteRequired), effects.toList())
        assertTrue(repository.reviews.isEmpty())
        assertEquals(OutgoingAction.RETURN, vm.uiState.value.sheet)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a blank note on Tolak is refused the same way`() = runTest(dispatcher) {
        asPrincipal()
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        vm.onActionClick(OutgoingAction.REJECT)

        vm.submit("")
        advanceUntilIdle()

        assertEquals(listOf<OutgoingLetterDetailEffect>(noteRequired), effects.toList())
        assertTrue(repository.decisions.isEmpty())
    }

    @Test
    fun `an optional blank note is sent as null`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onActionClick(OutgoingAction.FORWARD)

        vm.submit("  ")
        advanceUntilIdle()

        assertEquals(ReviewAction.Forward(null), repository.reviews.single().action)
        assertEquals("ol-1", repository.reviews.single().id)
    }

    @Test
    fun `an optional note is trimmed, for Teruskan and for Setujui`() = runTest(dispatcher) {
        asCoordinator()
        var vm = viewModel()
        advanceUntilIdle()
        vm.onActionClick(OutgoingAction.FORWARD)
        vm.submit(" Silakan ")
        advanceUntilIdle()
        assertEquals(ReviewAction.Forward("Silakan"), repository.reviews.single().action)

        asPrincipal()
        vm = viewModel()
        advanceUntilIdle()
        vm.onActionClick(OutgoingAction.APPROVE)
        vm.submit(" Setuju ")
        advanceUntilIdle()
        assertEquals(DecisionAction.Approve("Setuju"), repository.decisions.single().action)
    }

    @Test
    fun `Kembalikan from the coordinator goes to review`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onActionClick(OutgoingAction.RETURN)

        vm.submit("Perbaiki tanggal")
        advanceUntilIdle()

        assertEquals(ReviewAction.Return("Perbaiki tanggal"), repository.reviews.single().action)
        assertTrue(repository.decisions.isEmpty())
    }

    @Test
    fun `Kembalikan from the principal goes to decide, and Tolak carries its note`() = runTest(dispatcher) {
        asPrincipal()
        repository.decideAnswer = { Resource.Success(repository.detailAnswer().data) }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onActionClick(OutgoingAction.RETURN)
        vm.submit("Perbaiki")
        advanceUntilIdle()
        vm.onActionClick(OutgoingAction.REJECT)
        vm.submit("Tidak sesuai")
        advanceUntilIdle()

        assertEquals(
            listOf(DecisionAction.Return("Perbaiki"), DecisionAction.Reject("Tidak sesuai")),
            repository.decisions.map { it.action },
        )
        assertTrue(repository.reviews.isEmpty())
    }

    @Test
    fun `success replaces the detail, marks the screen changed and says so`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        val forwarded = outgoingDetail(status = OutgoingLetterStatus.AWAITING_APPROVAL, can = outgoingCan())
        repository.reviewAnswer = { Resource.Success(forwarded) }
        vm.onActionClick(OutgoingAction.FORWARD)

        vm.submit("")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(forwarded, state.detail)
        assertTrue(state.changed)
        assertNull(state.sheet)
        assertFalse(state.isSubmitting)
        assertTrue(state.actions.isEmpty())
        assertEquals(
            listOf<OutgoingLetterDetailEffect>(OutgoingLetterDetailEffect.ShowToast("Draf diteruskan ke kepala sekolah", isError = false)),
            effects.toList(),
        )
        assertEquals("no reload needed when the answer carries the letter", 1, repository.loads.size)
    }

    @Test
    fun `E-620028 reloads the letter, closes the sheet and toasts the server text`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        repository.reviewAnswer = { Resource.Error("Surat keluar ini baru saja berubah", code = "E-620028") }
        val fresh = outgoingDetail(status = OutgoingLetterStatus.AWAITING_APPROVAL, can = outgoingCan())
        vm.onActionClick(OutgoingAction.FORWARD)
        repository.detailAnswer = { Resource.Success(fresh) }

        vm.submit("")
        advanceUntilIdle()

        assertEquals(2, repository.loads.size)
        assertEquals(fresh, vm.uiState.value.detail)
        assertNull(vm.uiState.value.sheet)
        assertFalse(vm.uiState.value.changed)
        assertEquals(
            listOf<OutgoingLetterDetailEffect>(OutgoingLetterDetailEffect.ShowToast("Surat keluar ini baru saja berubah")),
            effects.toList(),
        )
    }

    @Test
    fun `any other error only toasts, keeps the sheet open and does not reload`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        repository.reviewAnswer = { Resource.Error("Anda tidak dapat melakukan aksi ini", code = "E-620027") }
        vm.onActionClick(OutgoingAction.FORWARD)

        vm.submit("")
        advanceUntilIdle()

        assertEquals(1, repository.loads.size)
        assertEquals(OutgoingAction.FORWARD, vm.uiState.value.sheet)
        assertFalse(vm.uiState.value.isSubmitting)
        assertFalse(vm.uiState.value.changed)
        assertEquals(
            listOf<OutgoingLetterDetailEffect>(OutgoingLetterDetailEffect.ShowToast("Anda tidak dapat melakukan aksi ini")),
            effects.toList(),
        )
    }

    @Test
    fun `a note over the limit is not sent`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onActionClick(OutgoingAction.RETURN)

        vm.submit("x".repeat(OUTGOING_NOTE_MAX_LENGTH + 1))
        advanceUntilIdle()

        assertTrue(repository.reviews.isEmpty())
    }

    @Test
    fun `a failed first load shows the error, and retry brings the letter`() = runTest(dispatcher) {
        repository.detailAnswer = { Resource.Error("Tidak ada koneksi") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Tidak ada koneksi", vm.uiState.value.error)

        asCoordinator()
        vm.onRetry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals("ol-1", vm.uiState.value.detail?.id)
    }

    @Test
    fun `a failed refresh keeps the letter and toasts`() = runTest(dispatcher) {
        asCoordinator()
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        repository.detailAnswer = { Resource.Error("Offline") }

        vm.onRefresh()
        advanceUntilIdle()

        assertEquals("ol-1", vm.uiState.value.detail?.id)
        assertNull(vm.uiState.value.error)
        assertEquals(listOf<OutgoingLetterDetailEffect>(OutgoingLetterDetailEffect.ShowToast("Offline")), effects.toList())
    }

    @Test
    fun `a returned letter exposes the note of its newest return`() = runTest(dispatcher) {
        repository.detailAnswer = {
            Resource.Success(
                outgoingDetail(
                    status = OutgoingLetterStatus.RETURNED_BY_COORDINATOR,
                    can = outgoingCan(),
                    versions = listOf(
                        outgoingVersion(1, VersionReason.SUBMITTED, null),
                        outgoingVersion(2, VersionReason.COORDINATOR_NOTE, "Perbaiki tanggal"),
                    ),
                ),
            )
        }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals("Perbaiki tanggal", vm.uiState.value.detail?.lastReturnNote)
    }
    @Test
    fun `Kembalikan offered under review stays a review when the caller may also decide`() = runTest(dispatcher) {
        repository.detailAnswer = { Resource.Success(outgoingDetail(can = outgoingCan(review = true, decide = true))) }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(OutgoingAction.FORWARD, OutgoingAction.RETURN), vm.uiState.value.actions)
        vm.onActionClick(OutgoingAction.RETURN)
        vm.submit("Perbaiki kop")
        advanceUntilIdle()

        assertEquals(ReviewAction.Return("Perbaiki kop"), repository.reviews.single().action)
        assertTrue(repository.decisions.isEmpty())
    }

    @Test
    fun `an accepted action without a detail still succeeds and reloads`() = runTest(dispatcher) {
        repository.detailAnswer = { Resource.Success(outgoingDetail(can = outgoingCan(review = true))) }
        repository.reviewAnswer = { Resource.Success(null) }
        val vm = viewModel()
        advanceUntilIdle()
        val loadsBefore = repository.loads.size

        vm.onActionClick(OutgoingAction.FORWARD)
        vm.submit("")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.changed)
        assertEquals(null, vm.uiState.value.sheet)
        assertEquals(loadsBefore + 1, repository.loads.size)
    }
}
