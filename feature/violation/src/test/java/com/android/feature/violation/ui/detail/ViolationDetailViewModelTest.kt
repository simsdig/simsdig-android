package com.android.feature.violation.ui.detail

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.OWNER_ID
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.usecase.DeleteViolationReportUseCase
import com.android.feature.violation.domain.usecase.GetViolationReportDetailUseCase
import com.android.feature.violation.domain.usecase.ReviewViolationReportUseCase
import com.android.feature.violation.failure
import com.android.feature.violation.navigation.ViolationRoutes
import com.android.feature.violation.report
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
class ViolationDetailViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getDetail = mockk<GetViolationReportDetailUseCase>()
    private val delete = mockk<DeleteViolationReportUseCase>()
    private val review = mockk<ReviewViolationReportUseCase>()
    private val ability = MutableStateFlow(Ability.from(listOf("submit:violation")))
    private val session = mockk<SessionRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { session.getCachedUserId() } returns OWNER_ID
        every { session.getAbilityFlow() } returns ability
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun loads(report: ViolationReport) {
        every { getDetail("vr") } returns flow {
            emit(Resource.Loading())
            emit(Resource.Success(report))
        }
    }

    private fun loadFails(message: String, code: String?) {
        every { getDetail("vr") } returns flow {
            emit(Resource.Loading())
            emit(failure<ViolationReport>(message, code))
        }
    }

    private fun viewModel() = ViolationDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(ViolationRoutes.ARG_VIOLATION_ID to "vr")),
        getReportDetail = getDetail,
        deleteReport = delete,
        reviewReport = review,
        sessionRepository = session
    )

    private fun TestScope.collectEffects(vm: ViolationDetailViewModel): List<ViolationDetailEffect> {
        val effects = mutableListOf<ViolationDetailEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.collect { effects += it } }
        return effects
    }

    @Test
    fun `delete is offered for the reporter's own pending report`() {
        loads(report("vr", ViolationStatus.PENDING))

        assertTrue(viewModel().uiState.value.canDelete)
    }

    @Test
    fun `delete is not offered for someone else's report, nor for a decided one`() {
        loads(report("vr", ViolationStatus.PENDING, reportedById = "usr_other"))
        assertFalse(viewModel().uiState.value.canDelete)

        loads(report("vr", ViolationStatus.APPROVED))
        assertFalse(viewModel().uiState.value.canDelete)

        loads(report("vr", ViolationStatus.REJECTED))
        assertFalse(viewModel().uiState.value.canDelete)
    }

    @Test
    fun `requesting a delete that is not allowed opens no dialog`() {
        loads(report("vr", ViolationStatus.APPROVED))
        val vm = viewModel()

        vm.requestDelete()

        assertFalse(vm.uiState.value.showDeleteDialog)
    }

    @Test
    fun `the reviewer note shows only on a rejected report, and points only once approved`() {
        loads(report("vr", ViolationStatus.REJECTED, reviewNote = "Bukti kurang"))
        assertEquals("Bukti kurang", viewModel().uiState.value.reviewNote)
        assertFalse(viewModel().uiState.value.showsPoints)

        loads(report("vr", ViolationStatus.APPROVED, reviewNote = "tidak tampil"))
        assertNull(viewModel().uiState.value.reviewNote)
        assertTrue(viewModel().uiState.value.showsPoints)
    }

    @Test
    fun `a confirmed delete emits Deleted and closes the dialog`() = runTest(dispatcher) {
        loads(report("vr", ViolationStatus.PENDING))
        every { delete("vr") } returns flow {
            emit(Resource.Loading())
            emit(Resource.Success(Unit))
        }
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.requestDelete()
        vm.confirmDelete()
        runCurrent()

        assertEquals(listOf<ViolationDetailEffect>(ViolationDetailEffect.Deleted("Laporan berhasil dihapus")), effects)
        assertFalse(vm.uiState.value.showDeleteDialog)
        assertFalse(vm.uiState.value.isDeleting)
    }

    @Test
    fun `E-540009 on delete toasts, tells the list it is stale and reloads the report`() = runTest(dispatcher) {
        loads(report("vr", ViolationStatus.PENDING))
        every { delete("vr") } returns flow {
            emit(Resource.Loading())
            emit(failure<Unit>("Laporan sudah ditinjau", "E-540009"))
        }
        val vm = viewModel()
        val effects = collectEffects(vm)
        loads(report("vr", ViolationStatus.APPROVED))

        vm.confirmDelete()
        runCurrent()

        assertEquals(
            listOf(ViolationDetailEffect.ShowToast("Laporan sudah ditinjau"), ViolationDetailEffect.ListIsStale),
            effects
        )
        assertEquals(ViolationStatus.APPROVED, vm.uiState.value.report?.status)
        assertFalse(vm.uiState.value.canDelete)
        verify(exactly = 2) { getDetail("vr") }
    }

    @Test
    fun `E-540005 on delete shows the message and tells the list it is stale`() = runTest(dispatcher) {
        loads(report("vr", ViolationStatus.PENDING))
        every { delete("vr") } returns flow {
            emit(Resource.Loading())
            emit(failure<Unit>("Laporan pelanggaran tidak ditemukan", "E-540005"))
        }
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.confirmDelete()
        runCurrent()

        assertEquals(listOf<ViolationDetailEffect>(ViolationDetailEffect.ListIsStale), effects)
        assertNull(vm.uiState.value.report)
        assertEquals("Laporan pelanggaran tidak ditemukan", vm.uiState.value.unavailableMessage)
    }

    @Test
    fun `any other delete failure toasts the message and keeps the report`() = runTest(dispatcher) {
        loads(report("vr", ViolationStatus.PENDING))
        every { delete("vr") } returns flow {
            emit(Resource.Loading())
            emit(failure<Unit>("Masalah koneksi internet"))
        }
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.confirmDelete()
        runCurrent()

        assertEquals(listOf<ViolationDetailEffect>(ViolationDetailEffect.ShowToast("Masalah koneksi internet")), effects)
        assertTrue(vm.uiState.value.canDelete)
        assertFalse(vm.uiState.value.isDeleting)
    }

    @Test
    fun `E-540005 on load leaves only the message and no report`() {
        loadFails("Laporan tidak ditemukan", "E-540005")

        val state = viewModel().uiState.value

        assertEquals("Laporan tidak ditemukan", state.unavailableMessage)
        assertNull(state.report)
        assertNull(state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun `E-540005 on load tells the list it is stale`() = runTest(dispatcher) {
        loadFails("Laporan tidak ditemukan", "E-540005")
        val vm = viewModel()
        val effects = collectEffects(vm)

        runCurrent()

        assertEquals(listOf<ViolationDetailEffect>(ViolationDetailEffect.ListIsStale), effects)
    }

    @Test
    fun `E-540008 on load is terminal as well`() {
        loadFails("Laporan ini hanya bisa dibuka oleh pelapornya.", "E-540008")

        assertEquals("Laporan ini hanya bisa dibuka oleh pelapornya.", viewModel().uiState.value.unavailableMessage)
    }

    @Test
    fun `a connection failure on load is retryable, not terminal`() {
        loadFails("Masalah koneksi internet", null)
        val vm = viewModel()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertNull(vm.uiState.value.unavailableMessage)

        loads(report("vr", ViolationStatus.PENDING))
        vm.load()

        assertNull(vm.uiState.value.error)
        assertEquals("vr", vm.uiState.value.report?.id)
    }

    private fun asManager() {
        ability.value = Ability.from(listOf("manage:violation"))
    }

    private fun reviewAnswers(decision: ViolationReview, result: Resource<Unit>) {
        every { review("vr", decision) } returns flow {
            emit(Resource.Loading())
            emit(result)
        }
    }

    @Test
    fun `review is offered only to a manager and only on a pending report`() {
        loads(report("vr", ViolationStatus.PENDING, reportedById = "usr_other"))
        assertFalse(viewModel().uiState.value.canReview)

        asManager()
        assertTrue(viewModel().uiState.value.canReview)

        loads(report("vr", ViolationStatus.APPROVED, reportedById = "usr_other"))
        assertFalse(viewModel().uiState.value.canReview)

        loads(report("vr", ViolationStatus.REJECTED, reportedById = "usr_other"))
        assertFalse(viewModel().uiState.value.canReview)
    }

    @Test
    fun `a manager may delete any reporter's pending report, never a decided one`() {
        asManager()
        loads(report("vr", ViolationStatus.PENDING, reportedById = "usr_other"))
        assertTrue(viewModel().uiState.value.canDelete)

        loads(report("vr", ViolationStatus.APPROVED, reportedById = "usr_other"))
        assertFalse(viewModel().uiState.value.canDelete)
    }

    @Test
    fun `approve asks first, then sends the decision, refreshes the list and reloads the report`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Approve, Resource.Success(Unit))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.confirmApprove()
        verify(exactly = 0) { review(any(), any()) }

        vm.requestApprove()
        assertTrue(vm.uiState.value.showApproveDialog)
        loads(report("vr", ViolationStatus.APPROVED))
        vm.confirmApprove()
        runCurrent()

        assertEquals(
            listOf(ViolationDetailEffect.ShowSuccess("Laporan disetujui"), ViolationDetailEffect.ListIsStale),
            effects
        )
        assertFalse(vm.uiState.value.showApproveDialog)
        assertEquals(ViolationStatus.APPROVED, vm.uiState.value.report?.status)
        assertFalse(vm.uiState.value.canReview)
    }

    @Test
    fun `reject cannot be sent with a blank note`() {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        val vm = viewModel()

        vm.requestReject()
        vm.onRejectNoteChange("   ")
        vm.confirmReject()

        assertEquals("Alasan penolakan wajib diisi", vm.uiState.value.rejectDialog.error)
        assertTrue(vm.uiState.value.rejectDialog.isVisible)
        verify(exactly = 0) { review(any(), any()) }
    }

    @Test
    fun `reject sends the trimmed note and closes the dialog`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Reject("Bukti kurang jelas"), Resource.Success(Unit))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.requestReject()
        vm.onRejectNoteChange("  Bukti kurang jelas ")
        vm.confirmReject()
        runCurrent()

        verify { review("vr", ViolationReview.Reject("Bukti kurang jelas")) }
        assertFalse(vm.uiState.value.rejectDialog.isVisible)
        assertEquals(
            listOf(ViolationDetailEffect.ShowSuccess("Laporan ditolak"), ViolationDetailEffect.ListIsStale),
            effects
        )
    }

    @Test
    fun `E-540007 means someone decided first, so it toasts, closes the dialog and reloads`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(
            ViolationReview.Approve,
            failure("Tidak dapat meninjau laporan dengan status APPROVED", "E-540007")
        )
        val vm = viewModel()
        val effects = collectEffects(vm)
        loads(report("vr", ViolationStatus.APPROVED))

        vm.requestApprove()
        vm.confirmApprove()
        runCurrent()

        assertEquals(
            listOf(
                ViolationDetailEffect.ShowToast("Tidak dapat meninjau laporan dengan status APPROVED"),
                ViolationDetailEffect.ListIsStale
            ),
            effects
        )
        assertFalse(vm.uiState.value.showApproveDialog)
        assertEquals(ViolationStatus.APPROVED, vm.uiState.value.report?.status)
        verify(exactly = 2) { getDetail("vr") }
    }

    @Test
    fun `a timed-out approval that landed reloads into the decision instead of leaving live buttons`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Approve, failure("Masalah koneksi internet"))
        val vm = viewModel()
        val effects = collectEffects(vm)
        loads(report("vr", ViolationStatus.APPROVED))

        vm.requestApprove()
        vm.confirmApprove()
        runCurrent()

        assertEquals(
            listOf(ViolationDetailEffect.ShowToast("Masalah koneksi internet"), ViolationDetailEffect.ListIsStale),
            effects
        )
        assertEquals(ViolationStatus.APPROVED, vm.uiState.value.report?.status)
        assertFalse(vm.uiState.value.canReview)
        verify(exactly = 2) { getDetail("vr") }
    }

    @Test
    fun `a refused rejection reloads and closes the dialog once the report is no longer pending`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Reject("alasan"), failure("Laporan sudah ditinjau", "E-540009"))
        val vm = viewModel()
        collectEffects(vm)
        loads(report("vr", ViolationStatus.REJECTED))

        vm.requestReject()
        vm.onRejectNoteChange("alasan")
        vm.confirmReject()
        runCurrent()

        assertFalse(vm.uiState.value.rejectDialog.isVisible)
        assertFalse(vm.uiState.value.canReview)
        verify(exactly = 2) { getDetail("vr") }
    }

    @Test
    fun `an offline rejection keeps the typed reason while the report is still pending`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Reject("alasan"), failure("Masalah koneksi internet"))
        val vm = viewModel()
        collectEffects(vm)

        vm.requestReject()
        vm.onRejectNoteChange("alasan")
        vm.confirmReject()
        runCurrent()

        assertTrue(vm.uiState.value.rejectDialog.isVisible)
        assertEquals("alasan", vm.uiState.value.rejectDialog.note)
        assertTrue(vm.uiState.value.canReview)
    }

    @Test
    fun `a note refused by the server stays in the dialog under the field`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        every { review("vr", ViolationReview.Reject("x")) } returns flow {
            emit(Resource.Loading())
            emit(
                Resource.Error<Unit>(
                    message = "Validasi gagal",
                    fieldErrors = listOf(FieldError("note", "Catatan maksimal 1000 karakter"))
                )
            )
        }
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.requestReject()
        vm.onRejectNoteChange("x")
        vm.confirmReject()
        runCurrent()

        assertTrue(vm.uiState.value.rejectDialog.isVisible)
        assertEquals("Catatan maksimal 1000 karakter", vm.uiState.value.rejectDialog.error)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `E-540005 on review leaves only the message and refreshes the list`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Approve, failure("Laporan pelanggaran tidak ditemukan", "E-540005"))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.requestApprove()
        vm.confirmApprove()
        runCurrent()

        assertNull(vm.uiState.value.report)
        assertEquals("Laporan pelanggaran tidak ditemukan", vm.uiState.value.unavailableMessage)
        assertEquals(listOf<ViolationDetailEffect>(ViolationDetailEffect.ListIsStale), effects)
    }

    @Test
    fun `a decision shows at once, even when the reload after it fails`() = runTest(dispatcher) {
        asManager()
        loads(report("vr", ViolationStatus.PENDING))
        reviewAnswers(ViolationReview.Reject("Bukti kurang"), Resource.Success(Unit))
        val vm = viewModel()
        loadFails("Masalah koneksi internet", null)

        vm.requestReject()
        vm.onRejectNoteChange("Bukti kurang")
        vm.confirmReject()
        runCurrent()

        val state = vm.uiState.value
        assertEquals(ViolationStatus.REJECTED, state.report?.status)
        assertEquals("Bukti kurang", state.reviewNote)
        assertFalse(state.canReview)
        assertFalse(state.canDelete)
    }
}
