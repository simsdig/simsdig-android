package com.android.feature.letter.ui.detail

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.domain.model.LetterRequestCan
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.usecase.DecideLetterRequestUseCase
import com.android.feature.letter.domain.usecase.DeleteLetterUseCase
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.letterDetail
import com.android.feature.letter.record
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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

/**
 * Reading one letter, and deleting it.
 *
 * The delete path is permanent — the server destroys the applicant's attachments and the reviewer's
 * result file with the record (CR-583) — so both of its gates are pinned here: the `manage:letter`
 * grant that makes the action visible at all, and the re-entry guard that stops a double tap from
 * firing two DELETEs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val users = com.android.feature.letter.FakeUserRepository()
    private val schoolTimeZone = SchoolTimeZone(school = { null })

    /** The one thing the screen reads off the session; the rest of that interface is inert here. */
    private val ability = MutableStateFlow(Ability.EMPTY)
    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LetterDetailViewModel(
        getLetterDetailUseCase = GetLetterDetailUseCase(repository),
        deleteLetterUseCase = DeleteLetterUseCase(repository),
        sessionRepository = session,
        decideLetterRequestUseCase = DecideLetterRequestUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(users),
        schoolTimeZone = schoolTimeZone,
    )

    private fun grant(vararg permissions: String) {
        ability.value = Ability.from(permissions.toList())
    }

    // ---- who may fix, and a child screen that changed the request ----

    @Test
    fun `only the applicant is offered the fix of a returned request`() = runTest {
        repository.detailAnswer = { Resource.Success(letterDetail(status = "REVISION")) }
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canRevise)

        users.answer = { Resource.Success(com.android.feature.letter.currentUser(id = "user-9", name = "Sri")) }
        val other = viewModel()
        other.loadDetail("letter-1")
        advanceUntilIdle()
        assertFalse(other.uiState.value.canRevise)
    }

    @Test
    fun `a resubmit from the form above re-reads the request and marks it changed`() = runTest {
        repository.detailAnswer = { Resource.Success(letterDetail(status = "REVISION")) }
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()
        assertEquals("REVISION", vm.uiState.value.letter?.status)

        repository.detailAnswer = { Resource.Success(letterDetail(status = "PROCESS")) }
        vm.onChangedBelow()
        advanceUntilIdle()

        assertEquals("PROCESS", vm.uiState.value.letter?.status)
        assertTrue(vm.uiState.value.changed)
    }

    // ---- the school's calendar ----

    @Test
    fun `a letter filed on the web shows the picked dates, for the filer and for the approver`() = runTest {
        // 26 and 27 Nov picked on the web at a school in WIT, stored as that school's midnights.
        schoolTimeZone.onSchoolZone("Asia/Jayapura")
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(beginDate = "2026-11-25T15:00:00.000Z", endDate = "2026-11-26T15:00:00.000Z")
            )
        }

        listOf("user-1", "user-9").forEach { reader ->
            users.answer = { Resource.Success(com.android.feature.letter.currentUser(id = reader, name = "Sri")) }
            val vm = viewModel()
            vm.loadDetail("letter-1")
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(reader, "26 Nov 2026", formatDate(state.letter?.beginDate, state.schoolZone))
            assertEquals(reader, "27 Nov 2026", formatDate(state.letter?.endDate, state.schoolZone))
        }
    }

    @Test
    fun `a refresh reads the dates in the zone heard meanwhile`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()
        assertEquals(SchoolTimeZone.FALLBACK, vm.uiState.value.schoolZone)

        schoolTimeZone.onSchoolZone("Asia/Jayapura")
        vm.refresh()
        advanceUntilIdle()

        assertEquals("Asia/Jayapura", vm.uiState.value.schoolZone.id)
    }

    // ---- loading ----

    @Test
    fun `a first read shows the full-screen loader`() = runTest {
        val inFlight = CompletableDeferred<Unit>()
        repository.detailInFlight = inFlight
        val vm = viewModel()

        vm.loadDetail("letter-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertFalse("a first read is not a pull-to-refresh", vm.uiState.value.isRefreshing)

        inFlight.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("letter-1", vm.uiState.value.letter?.id)
    }

    @Test
    fun `a refresh shows the pull indicator instead, leaving the content on screen`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        val inFlight = CompletableDeferred<Unit>()
        repository.detailInFlight = inFlight
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isRefreshing)
        assertFalse("the loaded letter must not be replaced by a spinner", vm.uiState.value.isLoading)
        assertEquals("letter-1", vm.uiState.value.letter?.id)

        inFlight.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a refresh before anything was loaded does nothing at all`() = runTest {
        val vm = viewModel()

        vm.refresh()
        advanceUntilIdle()

        assertTrue("no letter id to refresh", repository.detailCalls.isEmpty())
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a failed read surfaces the message on screen and as a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Surat tidak ditemukan (E-100005)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.loadDetail("letter-1")
        advanceUntilIdle()

        assertEquals("Surat tidak ditemukan (E-100005)", vm.uiState.value.error)
        assertNull(vm.uiState.value.letter)
        assertEquals(
            listOf(LetterDetailEffect.ShowToast("Surat tidak ditemukan (E-100005)")),
            effects
        )
    }

    @Test
    fun `a second read clears the error left by the first`() = runTest {
        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        repository.detailAnswer = { Resource.Success(letterDetail()) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals("letter-1", vm.uiState.value.letter?.id)
    }

    // ---- who may delete ----

    @Test
    fun `the trash action follows manage letter`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse("nothing is granted before a session loads", vm.uiState.value.canDeleteLetter)

        grant("manage:letter")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canDeleteLetter)
    }

    @Test
    fun `a superadmin reaches it through the wildcard`() = runTest {
        val vm = viewModel()
        grant("manage:all")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canDeleteLetter)
    }

    @Test
    fun `raising a letter does not entitle you to delete one`() = runTest {
        val vm = viewModel()
        grant("submit:letter")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canDeleteLetter)
    }

    // ---- deleting ----

    @Test
    fun `confirming a delete closes the dialog and reports the letter gone`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        vm.requestDelete()
        assertTrue(vm.uiState.value.isDeleteDialogVisible)

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("letter-1"), repository.deleted)
        assertFalse(vm.uiState.value.isDeleteDialogVisible)
        assertFalse(vm.uiState.value.isDeleting)
        assertEquals(listOf(LetterDetailEffect.LetterDeleted), effects)
    }

    @Test
    fun `a refused delete says so and leaves the reader on the screen`() = runTest {
        repository.deleteAnswer = { Resource.Error("Anda tidak memiliki akses (E-100004)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(
            listOf(LetterDetailEffect.ShowToast("Anda tidak memiliki akses (E-100004)")),
            effects
        )
        assertFalse(vm.uiState.value.isDeleting)
    }

    @Test
    fun `a double tap on Hapus sends one DELETE, not two`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        // `isDeleting` is raised synchronously, before the coroutine is even launched — which is
        // the only reason the second tap cannot slip through the gap.
        vm.confirmDelete()
        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("letter-1"), repository.deleted)
    }

    @Test
    fun `confirming with no letter loaded leaves the dialog stuck open`() = runTest {
        val vm = viewModel()
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()

        // `currentLetterId ?: return` runs *before* the state update, so the dialog is never
        // dismissed and the reader is left tapping a button that does nothing.
        assertTrue(vm.uiState.value.isDeleteDialogVisible)
        assertFalse(vm.uiState.value.isDeleting)
        assertTrue(repository.deleted.isEmpty())
    }

    @Test
    fun `dismissing the dialog cancels nothing but the dialog`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        vm.requestDelete()
        vm.dismissDeleteDialog()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isDeleteDialogVisible)
        assertTrue(repository.deleted.isEmpty())
    }

    // ---- navigation ----

    @Test
    fun `the revise button carries the letter id`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.navigateToRevise("letter-1")
        advanceUntilIdle()

        assertEquals(listOf(LetterDetailEffect.NavigateToRevise("letter-1")), effects)
    }

    // ---- SG-497: the approver's answer ----

    private fun approverDetail(approve: Boolean = true, decline: Boolean = true) =
        letterDetail().copy(can = LetterRequestCan(approve = approve, decline = decline))

    private fun loadedAsApprover(approve: Boolean = true, decline: Boolean = true): LetterDetailViewModel {
        repository.detailAnswer = { Resource.Success(approverDetail(approve, decline)) }
        return viewModel().also {
            it.loadDetail("letter-1")
            dispatcher.scheduler.advanceUntilIdle()
        }
    }

    @Test
    fun `the decision actions follow can approve and can decline`() = runTest {
        val vm = loadedAsApprover(approve = true, decline = false)

        assertTrue(vm.uiState.value.canApprove)
        assertFalse(vm.uiState.value.canDecline)
        assertTrue(vm.uiState.value.hasDecisionActions)

        vm.onDecisionClick(RequestDecisionKind.DECLINE)
        assertNull("a decline the letter does not offer never opens", vm.uiState.value.decisionSheet)
        vm.onDecisionClick(RequestDecisionKind.APPROVE)
        assertEquals(RequestDecisionKind.APPROVE, vm.uiState.value.decisionSheet)
    }

    @Test
    fun `a letter with no can block offers no decision`() = runTest {
        val vm = viewModel()
        vm.loadDetail("letter-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.hasDecisionActions)
        vm.onDecisionClick(RequestDecisionKind.APPROVE)
        assertNull(vm.uiState.value.decisionSheet)
    }

    @Test
    fun `an approval with a blank note is sent with no note, then reloads and marks changed`() = runTest {
        val vm = loadedAsApprover()
        val effects = record(vm.effect)
        vm.onDecisionClick(RequestDecisionKind.APPROVE)

        vm.decide("   ")
        advanceUntilIdle()

        assertEquals(listOf("letter-1" to RequestDecision.Approve(null)), repository.decisions)
        assertEquals(2, repository.detailCalls.size)
        assertTrue(vm.uiState.value.changed)
        assertNull(vm.uiState.value.decisionSheet)
        assertFalse(vm.uiState.value.isDeciding)
        assertEquals(listOf<LetterDetailEffect>(LetterDetailEffect.ShowSuccess("Pengajuan disetujui")), effects.toList())
    }

    @Test
    fun `an approval note is trimmed`() = runTest {
        val vm = loadedAsApprover()
        vm.onDecisionClick(RequestDecisionKind.APPROVE)

        vm.decide(" Silakan ")
        advanceUntilIdle()

        assertEquals(RequestDecision.Approve("Silakan"), repository.decisions.single().second)
    }

    @Test
    fun `a decline needs a note, and a blank one never reaches the repository`() = runTest {
        val vm = loadedAsApprover()
        val effects = record(vm.effect)
        vm.onDecisionClick(RequestDecisionKind.DECLINE)

        vm.decide("  ")
        advanceUntilIdle()

        assertTrue(repository.decisions.isEmpty())
        assertEquals(listOf<LetterDetailEffect>(LetterDetailEffect.ShowToast("Catatan wajib diisi")), effects.toList())
        assertEquals(RequestDecisionKind.DECLINE, vm.uiState.value.decisionSheet)
        assertFalse(vm.uiState.value.changed)
    }

    @Test
    fun `a decline with a note is sent`() = runTest {
        val vm = loadedAsApprover()
        vm.onDecisionClick(RequestDecisionKind.DECLINE)

        vm.decide("Poin pelanggaran masih tinggi")
        advanceUntilIdle()

        assertEquals(RequestDecision.Decline("Poin pelanggaran masih tinggi"), repository.decisions.single().second)
        assertTrue(vm.uiState.value.changed)
    }

    @Test
    fun `an error toasts, keeps the sheet and does not mark changed or reload`() = runTest {
        val vm = loadedAsApprover()
        val effects = record(vm.effect)
        repository.decideAnswer = { Resource.Error("Pengajuan ini tidak sedang menunggu persetujuan") }
        vm.onDecisionClick(RequestDecisionKind.APPROVE)

        vm.decide("")
        advanceUntilIdle()

        assertEquals(1, repository.detailCalls.size)
        assertFalse(vm.uiState.value.changed)
        assertFalse(vm.uiState.value.isDeciding)
        assertEquals(RequestDecisionKind.APPROVE, vm.uiState.value.decisionSheet)
        assertEquals(
            listOf<LetterDetailEffect>(LetterDetailEffect.ShowToast("Pengajuan ini tidak sedang menunggu persetujuan")),
            effects.toList(),
        )
    }

    @Test
    fun `a note over the limit is not sent, and deciding with no sheet open does nothing`() = runTest {
        val vm = loadedAsApprover()

        vm.decide("catatan")
        vm.onDecisionClick(RequestDecisionKind.APPROVE)
        vm.decide("x".repeat(REQUEST_NOTE_MAX_LENGTH + 1))
        advanceUntilIdle()

        assertTrue(repository.decisions.isEmpty())
    }
}
