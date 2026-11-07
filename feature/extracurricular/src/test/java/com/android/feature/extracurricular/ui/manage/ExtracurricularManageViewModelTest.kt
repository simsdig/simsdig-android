package com.android.feature.extracurricular.ui.manage

import androidx.lifecycle.ViewModel
import com.android.core.common.Resource
import com.android.feature.extracurricular.CLUB_ID
import com.android.feature.extracurricular.FakeExtracurricularRepository
import com.android.feature.extracurricular.club
import com.android.feature.extracurricular.clubTest
import com.android.feature.extracurricular.draftOf
import com.android.feature.extracurricular.faq
import com.android.feature.extracurricular.member
import com.android.feature.extracurricular.program
import com.android.feature.extracurricular.record
import com.android.feature.extracurricular.schedule
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.usecase.AddExternalMemberUseCase
import com.android.feature.extracurricular.domain.usecase.GetManagedClubUseCase
import com.android.feature.extracurricular.domain.usecase.RemoveMemberUseCase
import com.android.feature.extracurricular.domain.usecase.ReviewMemberUseCase
import com.android.feature.extracurricular.domain.usecase.UpdateClubUseCase
import com.android.feature.extracurricular.domain.usecase.UpdateMemberRoleUseCase
import com.android.feature.extracurricular.domain.usecase.UploadExtracurricularImageUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The pembina's console. Members are written the moment they are acted on; the record is edited as a
 * draft and committed by one save.
 *
 * What holds the screen honest here is the refetch, not the write. Every write ends in `finish()`,
 * which reports the outcome, re-reads the record and only then releases the flag that was disabling
 * the row — so the tests below hold that read open on purpose, because "released after the write"
 * and "released after the read" look identical once both have finished.
 *
 * The other half is what a reload is allowed to overwrite. A pembina midway through typing a
 * schedule must not lose it because they approved an applicant, and a dialog that addresses a row by
 * *position* must never have the list swapped underneath it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtracurricularManageViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExtracurricularRepository()
    private val uploadImage = mockk<UploadExtracurricularImageUseCase>()
    private val built = mutableListOf<ViewModel>()

    private var uploadAnswer: () -> Resource<String> = { Resource.Success("temp/EXTRACURRICULAR/new.webp") }
    private var uploadGate: CompletableDeferred<Unit>? = null
    private val uploadCalls = mutableListOf<String>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { uploadImage(any(), any(), any()) } coAnswers {
            uploadCalls += firstArg<String>()
            uploadGate?.await()
            uploadAnswer()
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ExtracurricularManageViewModel(
        getManagedClub = GetManagedClubUseCase(repository),
        reviewMember = ReviewMemberUseCase(repository),
        updateMemberRole = UpdateMemberRoleUseCase(repository),
        removeMember = RemoveMemberUseCase(repository),
        addExternalMember = AddExternalMemberUseCase(repository),
        updateClub = UpdateClubUseCase(repository),
        uploadImage = uploadImage,
    ).also { built += it }

    private fun ExtracurricularManageEffect.toast(): ExtracurricularManageEffect.ShowToast =
        this as ExtracurricularManageEffect.ShowToast

    // ---------- load ----------

    @Test
    fun `a blank id is not a club`() = clubTest(built) {
        val vm = viewModel()

        vm.load("   ")
        advanceUntilIdle()

        assertTrue(repository.managedCalls.isEmpty())
    }

    /** The screen re-runs its `LaunchedEffect`; the same club twice must not cost a second read. */
    @Test
    fun `loading the same club again is a no-op`() = clubTest(built) {
        val vm = viewModel()

        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        assertEquals(listOf(CLUB_ID), repository.managedCalls)
        assertEquals(CLUB_ID, vm.uiState.value.club?.id)
        assertNotNull("the draft is laid over the record it was read from", vm.uiState.value.draft)
        assertFalse(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun `a different club is read even from a loaded screen`() = clubTest(built) {
        val vm = viewModel()

        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.load("club-2")
        advanceUntilIdle()

        assertEquals(listOf(CLUB_ID, "club-2"), repository.managedCalls)
    }

    @Test
    fun `retry re-reads the club the screen was opened on`() = clubTest(built) {
        repository.managedAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.showError)

        repository.managedAnswer = { Resource.Success(club()) }
        vm.retry()
        advanceUntilIdle()

        assertEquals(2, repository.managedCalls.size)
        assertNull(vm.uiState.value.error)
        assertEquals(CLUB_ID, vm.uiState.value.club?.id)
    }

    /**
     * With the record already showing, a failed refetch is otherwise invisible — the write it
     * followed reported success and the stale row just sits there — so it has to speak up.
     */
    @Test
    fun `a failed refetch behind a loaded club says so out loud`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        repository.managedAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.retry()
        advanceUntilIdle()

        assertFalse("the record is still on screen", vm.uiState.value.showError)
        assertEquals(
            listOf("Masalah koneksi internet"),
            effects.map { it.toast().message },
        )
    }

    @Test
    fun `a failed first read is an error card and no toast`() = clubTest(built) {
        repository.managedAnswer = { Resource.Error("Ekstrakurikuler tidak ditemukan") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(CLUB_ID)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showError)
        assertTrue("nothing on screen to explain away", effects.isEmpty())
    }

    @Test
    fun `switching tabs is the one thing that touches nothing else`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onTabChange(ManageTab.PROFILE)

        assertEquals(ManageTab.PROFILE, vm.uiState.value.tab)
        assertEquals(1, repository.managedCalls.size)
    }

    // ---------- the review queue ----------

    /**
     * Released only after the refetch, not after the write: in between, the row is still drawn as
     * pending, and a second tap would review a row the server has already settled.
     */
    @Test
    fun `an approval keeps its row busy until the refetch lands`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        val gate = CompletableDeferred<Unit>()
        repository.managedGate = gate
        vm.onApprove(member(id = "member-1"))
        advanceUntilIdle()

        assertEquals("the write has already landed", 1, repository.reviewCalls.size)
        assertEquals("but the row is still disabled", "member-1", vm.uiState.value.busyMemberId)

        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.busyMemberId)
        assertEquals(2, repository.managedCalls.size)
    }

    @Test
    fun `a second tap while a row is busy is dropped`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        repository.managedGate = CompletableDeferred()

        vm.onApprove(member(id = "member-1"))
        advanceUntilIdle()
        vm.onApprove(member(id = "member-1"))
        advanceUntilIdle()

        assertEquals(1, repository.reviewCalls.size)
    }

    /** A row the student projection handed over has no id, so there is nothing to address. */
    @Test
    fun `a row with no id cannot be approved`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onApprove(member(id = null))
        advanceUntilIdle()

        assertTrue(repository.reviewCalls.isEmpty())
        assertNull(vm.uiState.value.busyMemberId)
    }

    @Test
    fun `an approval names the applicant in its toast`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onApprove(member(id = "member-1", name = "Budi"))
        advanceUntilIdle()

        val toast = effects.single().toast()
        assertEquals("Budi disetujui", toast.message)
        assertFalse(toast.isError)
        assertTrue(repository.reviewCalls.single().approve)
    }

    @Test
    fun `a refused approval reports the server's own words`() = clubTest(built) {
        repository.reviewAnswer = { Resource.Error("Sudah diproses") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onApprove(member(id = "member-1"))
        advanceUntilIdle()

        assertTrue(effects.single().toast().isError)
        assertEquals("Sudah diproses", effects.single().toast().message)
        assertEquals("a failed write is re-read too", 2, repository.managedCalls.size)
    }

    // ---------- rejection ----------

    /** The server refuses a rejection with no reason, and it is all the applicant will be shown. */
    @Test
    fun `a rejection without a reason never leaves the dialog`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onRejectClick(member(id = "member-1"))
        vm.onRejectNoteChange("   ")
        vm.confirmReject()
        advanceUntilIdle()

        assertEquals(
            "Alasan penolakan wajib diisi",
            (vm.uiState.value.dialog as ManageDialog.Reject).error,
        )
        assertTrue(repository.reviewCalls.isEmpty())
    }

    @Test
    fun `a reason longer than the server accepts is refused here first`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onRejectClick(member(id = "member-1"))
        vm.onRejectNoteChange("A".repeat(FieldLimits.REVIEW_NOTE + 1))
        vm.confirmReject()
        advanceUntilIdle()

        assertEquals(
            "Alasan maksimal ${FieldLimits.REVIEW_NOTE} karakter",
            (vm.uiState.value.dialog as ManageDialog.Reject).error,
        )
        assertTrue(repository.reviewCalls.isEmpty())
    }

    @Test
    fun `a rejection sends the trimmed reason and closes the dialog`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onRejectClick(member(id = "member-1", name = "Budi"))
        vm.onRejectNoteChange("  Kuota penuh  ")
        vm.confirmReject()
        advanceUntilIdle()

        val call = repository.reviewCalls.single()
        assertFalse(call.approve)
        assertEquals("Kuota penuh", call.note)
        assertNull(vm.uiState.value.dialog)
        assertEquals("Pengajuan Budi ditolak", effects.single().toast().message)
    }

    /** A failure leaves the form standing so what the pembina typed is not thrown away. */
    @Test
    fun `a refused rejection leaves the form open`() = clubTest(built) {
        repository.reviewAnswer = { Resource.Error("Sudah diproses") }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onRejectClick(member(id = "member-1"))
        vm.onRejectNoteChange("Kuota penuh")
        vm.confirmReject()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.dialog is ManageDialog.Reject)
        assertFalse(vm.uiState.value.isDialogSubmitting)
    }

    @Test
    fun `a dialog cannot be dismissed while its write is in flight`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        repository.managedGate = CompletableDeferred()

        vm.onRejectClick(member(id = "member-1"))
        vm.onRejectNoteChange("Kuota penuh")
        vm.confirmReject()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isDialogSubmitting)

        vm.dismissDialog()
        assertTrue("the flag outlives the write, and the form with it", vm.uiState.value.isDialogSubmitting)
    }

    @Test
    fun `a dialog nobody is writing through closes on request`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onRejectClick(member(id = "member-1"))
        assertTrue(vm.uiState.value.dialog is ManageDialog.Reject)

        vm.dismissDialog()

        assertNull(vm.uiState.value.dialog)
    }

    @Test
    fun `typing a new reason clears the error under it`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onRejectClick(member(id = "member-1"))
        vm.confirmReject()
        advanceUntilIdle()

        vm.onRejectNoteChange("Kuota penuh")

        val dialog = vm.uiState.value.dialog as ManageDialog.Reject
        assertNull(dialog.error)
        assertEquals("Kuota penuh", dialog.note)
    }

    // ---------- roles and external members ----------

    /**
     * Blanking the field cannot reach the server: its schema accepts a non-empty string or nothing
     * at all, so an omitted key leaves the old label standing. Saying so beats reporting a success
     * that did not happen.
     */
    @Test
    fun `an existing role label cannot be blanked from the app`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditRoleClick(member(id = "member-1", roleLabel = "Kapten"))
        vm.onMemberDraftChange(MemberDraft(name = "Budi", roleLabel = "   "))
        vm.confirmMemberDraft()
        advanceUntilIdle()

        assertEquals(
            "Sebutan tidak bisa dikosongkan dari aplikasi, hanya diganti",
            (vm.uiState.value.dialog as ManageDialog.EditRole).draft.error,
        )
        assertTrue(repository.roleCalls.isEmpty())
    }

    @Test
    fun `a member who never had a label may still be left without one`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditRoleClick(member(id = "member-1", roleLabel = null))
        vm.onMemberDraftChange(MemberDraft(name = "Budi", role = ExtracurricularRole.HEAD))
        vm.confirmMemberDraft()
        advanceUntilIdle()

        val call = repository.roleCalls.single()
        assertEquals(ExtracurricularRole.HEAD, call.role)
        assertNull(call.roleLabel)
        assertNull(vm.uiState.value.dialog)
    }

    @Test
    fun `a role label longer than the server accepts is refused here first`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditRoleClick(member(id = "member-1"))
        vm.onMemberDraftChange(MemberDraft(roleLabel = "K".repeat(FieldLimits.ROLE_LABEL + 1)))
        vm.confirmMemberDraft()
        advanceUntilIdle()

        assertEquals(
            "Sebutan maksimal ${FieldLimits.ROLE_LABEL} karakter",
            (vm.uiState.value.dialog as ManageDialog.EditRole).draft.error,
        )
        assertTrue(repository.roleCalls.isEmpty())
    }

    @Test
    fun `editing a role sends the trimmed label and names the member in its toast`() = clubTest(built) {
        val row = member(id = "member-1", name = "Budi")
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditRoleClick(row)
        vm.onMemberDraftChange(MemberDraft(name = "Budi", role = ExtracurricularRole.HEAD, roleLabel = "  Kapten  "))
        vm.confirmMemberDraft()
        advanceUntilIdle()

        val call = repository.roleCalls.single()
        assertEquals(row, call.member)
        assertEquals("Kapten", call.roleLabel)
        assertEquals("Peran Budi diperbarui", effects.single().toast().message)
    }

    @Test
    fun `an added member needs a name that fits`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddMemberClick()
        vm.onMemberDraftChange(MemberDraft(name = "   "))
        vm.confirmMemberDraft()
        advanceUntilIdle()
        assertEquals("Nama wajib diisi", (vm.uiState.value.dialog as ManageDialog.AddMember).draft.error)

        vm.onMemberDraftChange(MemberDraft(name = "N".repeat(FieldLimits.MEMBER_NAME + 1)))
        vm.confirmMemberDraft()
        advanceUntilIdle()
        assertEquals(
            "Nama maksimal ${FieldLimits.MEMBER_NAME} karakter",
            (vm.uiState.value.dialog as ManageDialog.AddMember).draft.error,
        )
        assertTrue(repository.addCalls.isEmpty())
    }

    @Test
    fun `an external member is added by their trimmed name and role`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddMemberClick()
        vm.onMemberDraftChange(
            MemberDraft(name = "  Pak Andi  ", role = ExtracurricularRole.COACH, roleLabel = "Pelatih Kepala")
        )
        vm.confirmMemberDraft()
        advanceUntilIdle()

        val call = repository.addCalls.single()
        assertEquals("Pak Andi", call.name)
        assertEquals(ExtracurricularRole.COACH, call.role)
        assertEquals("Pelatih Kepala", call.roleLabel)
        assertEquals("Pak Andi ditambahkan", effects.single().toast().message)
        assertNull(vm.uiState.value.dialog)
    }

    @Test
    fun `confirming a member form with no member dialog open does nothing`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onMemberDraftChange(MemberDraft(name = "Pak Andi"))
        vm.confirmMemberDraft()
        advanceUntilIdle()

        assertTrue(repository.addCalls.isEmpty())
        assertTrue(repository.roleCalls.isEmpty())
        assertNull(vm.uiState.value.dialog)
    }

    @Test
    fun `removing a member is confirmed first, and a row with no id cannot be`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onRemoveMemberClick(member(id = null))
        vm.confirmRemoveMember()
        advanceUntilIdle()
        assertTrue(repository.removeCalls.isEmpty())

        vm.onRemoveMemberClick(member(id = "member-1", name = "Budi"))
        vm.confirmRemoveMember()
        advanceUntilIdle()
        assertEquals(CLUB_ID to "member-1", repository.removeCalls.single())
        assertEquals("Budi dikeluarkan", effects.single().toast().message)
    }

    // ---------- the nested lists ----------

    /** `replacingOrAdding(null, …)` — a dialog opened with no index is a new entry. */
    @Test
    fun `a schedule added with no index is appended`() = clubTest(built) {
        repository.managedAnswer = { Resource.Success(club(schedules = listOf(schedule()))) }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddScheduleClick()
        vm.onScheduleDraftChange(ScheduleDraft(dayOfWeek = 4, startTime = "16:00", endTime = "18:00"))
        vm.confirmScheduleDraft()

        assertEquals(listOf(1, 4), vm.uiState.value.schedules.map { it.dayOfWeek })
        assertNull("a confirmed entry closes its dialog", vm.uiState.value.dialog)
        assertTrue(vm.uiState.value.hasUnsavedChanges)
    }

    /** `replacingOrAdding(index, …)` with an index that still exists — the row is rewritten. */
    @Test
    fun `a schedule edited at an index that exists is rewritten in place`() = clubTest(built) {
        repository.managedAnswer = {
            Resource.Success(club(schedules = listOf(schedule(), schedule(dayOfWeek = 5))))
        }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditScheduleClick(1)
        assertEquals(5, (vm.uiState.value.dialog as ManageDialog.EditSchedule).draft.dayOfWeek)
        vm.onScheduleDraftChange(ScheduleDraft(dayOfWeek = 6, startTime = "08:00", endTime = "10:00"))
        vm.confirmScheduleDraft()

        assertEquals(listOf(1, 6), vm.uiState.value.schedules.map { it.dayOfWeek })
        assertEquals(2, vm.uiState.value.schedules.size)
    }

    /**
     * The third case, and the one that matters: the caller asked to *rewrite* a row, and turning
     * that into a new one would quietly duplicate an entry whose original had already gone. The
     * dialog stays open across a delete, so this is reachable from the screen itself.
     */
    @Test
    fun `a schedule edited at an index that has gone is dropped, not appended`() = clubTest(built) {
        repository.managedAnswer = {
            Resource.Success(club(schedules = listOf(schedule(), schedule(dayOfWeek = 5))))
        }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditScheduleClick(1)
        vm.onDeleteSchedule(1)
        vm.onDeleteSchedule(0)
        assertTrue(vm.uiState.value.schedules.isEmpty())
        assertTrue("the editor is still open over an index that no longer exists",
            vm.uiState.value.dialog is ManageDialog.EditSchedule)

        vm.onScheduleDraftChange(ScheduleDraft(dayOfWeek = 6, startTime = "08:00", endTime = "10:00"))
        vm.confirmScheduleDraft()

        assertTrue("nothing was appended in its place", vm.uiState.value.schedules.isEmpty())
    }

    @Test
    fun `an invalid schedule stays in its dialog and changes nothing`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val before = vm.uiState.value.schedules

        vm.onAddScheduleClick()
        vm.onScheduleDraftChange(ScheduleDraft(startTime = "17:00", endTime = "15:00"))
        vm.confirmScheduleDraft()

        assertEquals(
            "Jam selesai harus setelah jam mulai",
            (vm.uiState.value.dialog as ManageDialog.EditSchedule).draft.error,
        )
        assertEquals(before, vm.uiState.value.schedules)
    }

    @Test
    fun `deleting a row leaves the editor open, and an index that never existed changes nothing`() =
        clubTest(built) {
            repository.managedAnswer = {
                Resource.Success(club(schedules = listOf(schedule(), schedule(dayOfWeek = 5))))
            }
            val vm = viewModel()
            vm.load(CLUB_ID)
            advanceUntilIdle()

            vm.onEditScheduleClick(0)
            vm.onDeleteSchedule(0)
            assertEquals(listOf(5), vm.uiState.value.schedules.map { it.dayOfWeek })
            assertTrue(vm.uiState.value.dialog is ManageDialog.EditSchedule)

            vm.onDeleteSchedule(7)
            assertEquals(listOf(5), vm.uiState.value.schedules.map { it.dayOfWeek })
        }

    @Test
    fun `an editor cannot be opened over a row that is not there`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onEditScheduleClick(9)
        vm.onEditProgramClick(9)
        vm.onEditFaqClick(9)

        assertNull(vm.uiState.value.dialog)
    }

    @Test
    fun `programs append, rewrite and delete the same way`() = clubTest(built) {
        repository.managedAnswer = { Resource.Success(club(programs = listOf(program()))) }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddProgramClick()
        vm.onProgramDraftChange(ProgramDraft(title = "  Turnamen  "))
        vm.confirmProgramDraft()
        assertEquals(listOf("Latihan rutin", "Turnamen"), vm.uiState.value.programs.map { it.title })

        vm.onEditProgramClick(0)
        vm.onProgramDraftChange(ProgramDraft(title = "Latihan pagi"))
        vm.confirmProgramDraft()
        assertEquals(listOf("Latihan pagi", "Turnamen"), vm.uiState.value.programs.map { it.title })

        vm.onDeleteProgram(0)
        assertEquals(listOf("Turnamen"), vm.uiState.value.programs.map { it.title })
    }

    @Test
    fun `an invalid program stays in its dialog`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddProgramClick()
        vm.onProgramDraftChange(ProgramDraft(title = "   "))
        vm.confirmProgramDraft()

        assertEquals(
            "Judul program wajib diisi",
            (vm.uiState.value.dialog as ManageDialog.EditProgram).draft.error,
        )
    }

    @Test
    fun `faqs append, rewrite and delete the same way`() = clubTest(built) {
        repository.managedAnswer = { Resource.Success(club(faqs = listOf(faq()))) }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddFaqClick()
        vm.onFaqDraftChange(FaqDraft(question = "Ada biaya?", answer = "Tidak."))
        vm.confirmFaqDraft()
        assertEquals(2, vm.uiState.value.faqs.size)

        vm.onEditFaqClick(1)
        vm.onFaqDraftChange(FaqDraft(question = "Ada biaya?", answer = "Iuran kas saja."))
        vm.confirmFaqDraft()
        assertEquals("Iuran kas saja.", vm.uiState.value.faqs.last().answer)

        vm.onDeleteFaq(1)
        assertEquals(1, vm.uiState.value.faqs.size)
    }

    @Test
    fun `an invalid faq stays in its dialog`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onAddFaqClick()
        vm.onFaqDraftChange(FaqDraft(question = "Ada biaya?", answer = "  "))
        vm.confirmFaqDraft()

        assertEquals("Jawaban wajib diisi", (vm.uiState.value.dialog as ManageDialog.EditFaq).draft.error)
    }

    @Test
    fun `confirming a list editor that is not open does nothing`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val before = vm.uiState.value.draft

        vm.confirmScheduleDraft()
        vm.confirmProgramDraft()
        vm.confirmFaqDraft()

        assertEquals(before, vm.uiState.value.draft)
    }

    // ---------- images ----------

    @Test
    fun `a picked banner is written into the draft with its local preview`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onImagePicked(
            target = ImageTarget.BANNER,
            fileName = "banner.webp",
            mimeType = "image/webp",
            bytes = byteArrayOf(1, 2, 3),
            previewUri = "content://media/42",
        )
        advanceUntilIdle()

        assertEquals("temp/EXTRACURRICULAR/new.webp", vm.uiState.value.draft?.imageKey)
        assertEquals("content://media/42", vm.uiState.value.draft?.imageUrl)
        assertNull(vm.uiState.value.uploading)
        assertEquals(listOf("banner.webp"), uploadCalls)
    }

    @Test
    fun `a picked program picture lands in the dialog that asked for it`() = clubTest(built) {
        repository.managedAnswer = { Resource.Success(club(programs = listOf(program()))) }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onEditProgramClick(0)

        vm.onImagePicked(
            target = ImageTarget.PROGRAM,
            fileName = "latihan.webp",
            mimeType = "image/webp",
            bytes = byteArrayOf(1),
            previewUri = "content://media/43",
        )
        advanceUntilIdle()

        val dialog = vm.uiState.value.dialog as ManageDialog.EditProgram
        assertEquals("temp/EXTRACURRICULAR/new.webp", dialog.draft.imageKey)
        assertEquals("content://media/43", dialog.draft.imageUrl)
        assertEquals("the draft itself is untouched until the dialog is confirmed",
            "core/extracurricular/latihan.webp", vm.uiState.value.programs.single().imageKey)
    }

    /** A silent no-op: the dialog was dismissed or replaced while the PUT was in flight. */
    @Test
    fun `a program picture that comes back to no dialog is dropped`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val before = vm.uiState.value.draft

        vm.onImagePicked(ImageTarget.PROGRAM, "latihan.webp", "image/webp", byteArrayOf(1), "content://43")
        advanceUntilIdle()

        assertNull(vm.uiState.value.dialog)
        assertEquals(before, vm.uiState.value.draft)
        assertNull(vm.uiState.value.uploading)
    }

    /** A second pick while one is in flight is dropped without any message. */
    @Test
    fun `a second pick while one is uploading is ignored`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        uploadGate = gate

        vm.onImagePicked(ImageTarget.BANNER, "first.webp", "image/webp", byteArrayOf(1), "content://1")
        advanceUntilIdle()
        assertEquals(ImageTarget.BANNER, vm.uiState.value.uploading)
        assertFalse("no edit may start while an upload is running", vm.uiState.value.isEditable)

        vm.onImagePicked(ImageTarget.BANNER, "second.webp", "image/webp", byteArrayOf(2), "content://2")
        advanceUntilIdle()
        assertEquals(listOf("first.webp"), uploadCalls)

        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.uploading)
    }

    /** An upload that fails touches nothing — the draft is left exactly as it was. */
    @Test
    fun `a failed upload only reports itself`() = clubTest(built) {
        uploadAnswer = { Resource.Error("Ukuran gambar maksimal 5 MB") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val before = vm.uiState.value.draft

        vm.onImagePicked(ImageTarget.BANNER, "huge.webp", "image/webp", ByteArray(8), "content://44")
        advanceUntilIdle()

        assertEquals(before, vm.uiState.value.draft)
        assertNull(vm.uiState.value.uploading)
        val toast = effects.single().toast()
        assertEquals("Ukuran gambar maksimal 5 MB", toast.message)
        assertTrue(toast.isError)
    }

    /** `editDraft` is a no-op before the record has loaded, so an early pick changes nothing. */
    @Test
    fun `a banner picked before the club has loaded goes nowhere`() = clubTest(built) {
        val vm = viewModel()

        vm.onImagePicked(ImageTarget.BANNER, "banner.webp", "image/webp", byteArrayOf(1), "content://45")
        advanceUntilIdle()

        assertNull(vm.uiState.value.draft)
    }

    @Test
    fun `removing a picture clears both the key and what was on screen`() = clubTest(built) {
        repository.managedAnswer = { Resource.Success(club(programs = listOf(program()))) }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onBannerRemoved()
        assertNull(vm.uiState.value.draft?.imageKey)
        assertNull(vm.uiState.value.draft?.imageUrl)

        vm.onEditProgramClick(0)
        vm.onProgramImageRemoved()
        val dialog = vm.uiState.value.dialog as ManageDialog.EditProgram
        assertNull(dialog.draft.imageKey)
        assertNull(dialog.draft.imageUrl)
    }

    // ---------- saving ----------

    @Test
    fun `nothing is saved before the club has loaded`() = clubTest(built) {
        val vm = viewModel()

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.updateClubCalls.isEmpty())
    }

    @Test
    fun `a draft that has not drifted is not sent`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.updateClubCalls.isEmpty())
    }

    @Test
    fun `a save in flight refuses a second one`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        repository.managedGate = CompletableDeferred()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))

        vm.save()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSaving)

        vm.save()
        advanceUntilIdle()
        assertEquals(1, repository.updateClubCalls.size)
    }

    /**
     * The flag outlives the write so nothing can be typed into lists that are about to be replaced —
     * the server renumbers the rows it rewrote, and this screen should be showing those.
     */
    @Test
    fun `saving stays busy until the refetch lands, and then adopts the server's copy`() =
        clubTest(built) {
            val vm = viewModel()
            vm.load(CLUB_ID)
            advanceUntilIdle()

            val gate = CompletableDeferred<Unit>()
            repository.managedGate = gate
            vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))
            vm.save()
            advanceUntilIdle()

            assertEquals(1, repository.updateClubCalls.size)
            assertTrue("still busy while the record is being re-read", vm.uiState.value.isSaving)

            repository.managedAnswer = { Resource.Success(club(title = "Basket Putri")) }
            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isSaving)
            assertEquals("Basket Putri", vm.uiState.value.draft?.title)
            assertFalse(vm.uiState.value.hasUnsavedChanges)
        }

    @Test
    fun `a save carries the record the draft started from beside the draft`() = clubTest(built) {
        val record = club()
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onDraftChange(draftOf(record).copy(shortDescription = "Klub basket putri"))
        vm.save()
        advanceUntilIdle()

        val call = repository.updateClubCalls.single()
        assertEquals(CLUB_ID, call.clubId)
        assertEquals(record, call.original)
        assertEquals("Klub basket putri", call.draft.shortDescription)
    }

    /**
     * `validate` measures `draft.title.trim().length` while `updateClub` sends `draft.title`
     * verbatim, so a title that is only long enough with its padding is refused — and one that
     * passes travels with its padding intact.
     */
    @Test
    fun `the title is measured trimmed and sent verbatim`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onDraftChange(draftOf(club()).copy(title = "  ab  "))
        vm.save()
        advanceUntilIdle()
        assertEquals("Judul minimal ${FieldLimits.TITLE_MIN} karakter", effects.single().toast().message)
        assertTrue(repository.updateClubCalls.isEmpty())

        vm.onDraftChange(draftOf(club()).copy(title = "  Basket Putri  "))
        vm.save()
        advanceUntilIdle()
        assertEquals(
            "the padding the validator ignored is on the wire",
            "  Basket Putri  ",
            repository.updateClubCalls.single().draft.title,
        )
    }

    @Test
    fun `the fields the server refuses outright are refused before the round trip`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val base = draftOf(club())

        val refusals = listOf(
            base.copy(title = "T".repeat(FieldLimits.TITLE + 1)) to
                "Judul maksimal ${FieldLimits.TITLE} karakter",
            base.copy(shortDescription = "   ") to "Deskripsi singkat wajib diisi",
            base.copy(shortDescription = "D".repeat(FieldLimits.SHORT_DESCRIPTION + 1)) to
                "Deskripsi singkat maksimal ${FieldLimits.SHORT_DESCRIPTION} karakter",
            base.copy(contactPhone = "0".repeat(FieldLimits.CONTACT_PHONE + 1)) to
                "Nomor telepon maksimal ${FieldLimits.CONTACT_PHONE} karakter",
            base.copy(contactEmail = "basket.sman1samarinda.sch.id") to "Email tidak valid",
        )

        refusals.forEach { (draft, _) ->
            vm.onDraftChange(draft)
            vm.save()
            advanceUntilIdle()
        }

        assertEquals(refusals.map { it.second }, effects.map { it.toast().message })
        assertTrue(repository.updateClubCalls.isEmpty())
    }

    @Test
    fun `a refused save reports the server's own words and keeps the edit`() = clubTest(built) {
        repository.updateClubAnswer = { Resource.Error("Kamu bukan pembina ekstrakurikuler ini") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.load(CLUB_ID)
        advanceUntilIdle()

        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))
        vm.save()
        advanceUntilIdle()

        val toast = effects.single().toast()
        assertEquals("Kamu bukan pembina ekstrakurikuler ini", toast.message)
        assertTrue(toast.isError)
        assertFalse(vm.uiState.value.isSaving)
        assertEquals("Basket Putri", vm.uiState.value.draft?.title)
        assertTrue(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun `a save that fails on the server keeps the edited lists and the new banner`() = clubTest(built) {
        repository.updateClubAnswer = { Resource.Error("Terjadi kesalahan: 503") }
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        val edited = draftOf(club()).copy(faqs = emptyList(), programs = emptyList(), imageKey = "temp/EXTRACURRICULAR/banner.jpg")

        vm.onDraftChange(edited)
        vm.save()
        advanceUntilIdle()

        assertEquals(edited, vm.uiState.value.draft)
        assertTrue(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun `discarding puts the draft back the way the record has it`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri", faqs = emptyList()))
        assertTrue(vm.uiState.value.hasUnsavedChanges)

        vm.discardChanges()

        assertEquals(draftOf(club()), vm.uiState.value.draft)
        assertFalse(vm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun `discarding before anything has loaded is harmless`() = clubTest(built) {
        val vm = viewModel()

        vm.discardChanges()
        vm.onDraftChange(draftOf(club()))

        assertNull("there is no draft to edit until the record is in", vm.uiState.value.draft)
    }

    // ---------- what a reload is allowed to overwrite ----------

    /**
     * Approving an applicant must not throw away the schedule the pembina was midway through
     * typing, so a member write's refetch leaves an edited draft alone.
     */
    @Test
    fun `a member write's refetch leaves an edited draft alone`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))

        repository.managedAnswer = { Resource.Success(club(title = "Basket")) }
        vm.onApprove(member(id = "member-1"))
        advanceUntilIdle()

        assertEquals("Basket Putri", vm.uiState.value.draft?.title)
        assertEquals("the record itself is still the server's", "Basket", vm.uiState.value.club?.title)
    }

    @Test
    fun `an untouched draft does adopt the server's copy`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()

        repository.managedAnswer = { Resource.Success(club(title = "Basket Putri")) }
        vm.onApprove(member(id = "member-1"))
        advanceUntilIdle()

        assertEquals("Basket Putri", vm.uiState.value.draft?.title)
    }

    /**
     * The rule the ticket calls out: a list editor addresses a row by *position*, and swapping the
     * list under it would send the edit to whatever now sits at that index. Adoption is refused
     * outright while one is open — even by an explicit reload, which otherwise always adopts.
     */
    @Test
    fun `a reload while a schedule editor is open does not adopt the server's copy`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))
        vm.onAddScheduleClick()

        repository.managedAnswer = { Resource.Success(club(title = "Dari server")) }
        vm.retry()
        advanceUntilIdle()

        assertEquals("Basket Putri", vm.uiState.value.draft?.title)
        assertEquals("Dari server", vm.uiState.value.club?.title)
        assertTrue("the editor is left standing", vm.uiState.value.dialog is ManageDialog.EditSchedule)
    }

    @Test
    fun `a reload while a program editor is open does not adopt the server's copy`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))
        vm.onAddProgramClick()

        repository.managedAnswer = { Resource.Success(club(title = "Dari server")) }
        vm.retry()
        advanceUntilIdle()

        assertEquals("Basket Putri", vm.uiState.value.draft?.title)
    }

    @Test
    fun `a reload while a faq editor is open does not adopt the server's copy`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))
        vm.onAddFaqClick()

        repository.managedAnswer = { Resource.Success(club(title = "Dari server")) }
        vm.retry()
        advanceUntilIdle()

        assertEquals("Basket Putri", vm.uiState.value.draft?.title)
    }

    /** An explicit reload with no editor open is exactly the case that *does* adopt. */
    @Test
    fun `an explicit reload with no editor open adopts the server's copy`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onDraftChange(draftOf(club()).copy(title = "Basket Putri"))

        repository.managedAnswer = { Resource.Success(club(title = "Dari server")) }
        vm.retry()
        advanceUntilIdle()

        assertEquals("Dari server", vm.uiState.value.draft?.title)
    }

    /**
     * A dialog whose member is gone — already settled, or removed by someone else — can only fail
     * from here, so it goes with them.
     */
    @Test
    fun `a dialog about a member who has left the record is dismissed by the reload`() = clubTest(built) {
        val vm = viewModel()
        vm.load(CLUB_ID)
        advanceUntilIdle()
        vm.onRejectClick(member(id = "member-1"))

        repository.managedAnswer = {
            Resource.Success(club(members = listOf(member(id = "member-2", status = MemberStatus.APPROVED))))
        }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.dialog)
    }
}
