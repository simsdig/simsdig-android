package com.android.feature.violation.ui.detail

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.OWNER_ID
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.usecase.DeleteViolationReportUseCase
import com.android.feature.violation.domain.usecase.GetViolationReportDetailUseCase
import com.android.feature.violation.failure
import com.android.feature.violation.navigation.ViolationRoutes
import com.android.feature.violation.report
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private val session = mockk<SessionRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { session.getCachedUserId() } returns OWNER_ID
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
}
