package com.android.feature.achievement.ui.detail

import android.util.Log
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UserRepository
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.achievement.FakeAchievementRepository
import com.android.feature.achievement.achievement
import com.android.feature.achievement.currentUser
import com.android.feature.achievement.domain.usecase.DeleteAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.VerifyAchievementUseCase
import com.android.feature.achievement.recordEffects
import com.android.feature.achievement.ui.components.AchievementStatus
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
 * What a verifier sees and can do on one achievement: Setujui, Tolak, Hapus.
 *
 * The buttons are mirrors of server rules (`E-120003` for a verification of anything but a pending
 * row), so each visibility clause is pinned on its own, and so is the rule that a tap is ignored
 * while another action is still in flight — a double tap would otherwise send two verifications and
 * surface the second one's `E-120003` as if the first had failed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementDetailModerationTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAchievementRepository()
    private val ability = MutableStateFlow(Ability.EMPTY)

    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    private val userRepository: UserRepository = mockk(relaxed = true) {
        coEvery { getCurrentUser(any()) } returns Resource.Success(currentUser())
    }

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.e(any(), any<String>()) } returns 0
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Log::class)
    }

    private fun viewModel() = AchievementDetailViewModel(
        getAchievementDetailUseCase = GetAchievementDetailUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
        sessionRepository = session,
        verifyAchievementUseCase = VerifyAchievementUseCase(repository),
        deleteAchievementUseCase = DeleteAchievementUseCase(repository)
    )

    private fun verifier() {
        ability.value = Ability.from(listOf("verify:achievement"))
    }

    private suspend fun TestScope.opened(
        status: String = "PENDING",
        asVerifier: Boolean = true
    ): AchievementDetailViewModel {
        if (asVerifier) verifier()
        repository.detail = Resource.Success(achievement(submittedById = "user-other", status = status))
        val vm = viewModel()
        vm.loadDetail("ach-1")
        advanceUntilIdle()
        return vm
    }

    // ---- visibility ----

    @Test
    fun `a verifier sees Setujui, Tolak and Hapus on a pending achievement`() = runTest {
        val state = opened().uiState.value

        assertTrue(state.canVerify)
        assertTrue(state.canDelete)
        assertTrue(state.canEdit)
    }

    @Test
    fun `an approved or rejected achievement offers a verifier Hapus and Ubah only`() = runTest {
        for (status in listOf("APPROVED", "REJECTED")) {
            val state = opened(status).uiState.value

            assertFalse(status, state.canVerify)
            assertTrue(status, state.canDelete)
            assertTrue(status, state.canEdit)
        }
    }

    @Test
    fun `someone without the grant sees none of the three even on their own pending row`() = runTest {
        repository.detail = Resource.Success(achievement(status = "PENDING"))
        val vm = viewModel()
        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canEdit)
        assertFalse(vm.uiState.value.canVerify)
        assertFalse(vm.uiState.value.canDelete)
    }

    @Test
    fun `a grant that arrives after the row opens the moderation controls`() = runTest {
        val vm = opened(asVerifier = false)
        assertFalse(vm.uiState.value.canVerify)

        verifier()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canVerify)
        assertTrue(vm.uiState.value.canDelete)
    }

    @Test
    fun `a refused read takes the controls away with the row`() = runTest {
        val vm = opened()

        repository.detail = Resource.Error("Gagal")
        vm.refresh()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canVerify)
        assertFalse(vm.uiState.value.canDelete)
    }

    // ---- approve ----

    @Test
    fun `approving sends APPROVED, shows the returned state and marks the list stale`() = runTest {
        val vm = opened()
        repository.verifyResult = Resource.Success(
            achievement(submittedById = "user-other", status = "APPROVED")
        )
        val effects = recordEffects(vm.effect)

        vm.approve()
        advanceUntilIdle()

        assertEquals(listOf(Triple("ach-1", true, null as String?)), repository.verified)
        assertEquals(AchievementStatus.APPROVED, vm.uiState.value.achievement?.status)
        assertFalse(vm.uiState.value.canVerify)
        assertFalse(vm.uiState.value.isActing)
        assertEquals(
            listOf(
                AchievementDetailEffect.ShowMessage("Prestasi disetujui", ToastType.SUCCESS),
                AchievementDetailEffect.ListChanged
            ),
            effects
        )
    }

    @Test
    fun `approving is not offered where the row is not pending`() = runTest {
        val vm = opened(status = "APPROVED")

        vm.approve()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.verified)
    }

    @Test
    fun `a second tap while the first is in flight is ignored`() = runTest {
        val vm = opened()
        repository.actionGate = CompletableDeferred()

        vm.approve()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isActing)

        vm.approve()
        vm.openRejectDialog()
        vm.requestDelete()
        advanceUntilIdle()

        assertEquals(1, repository.verified.size)
        assertFalse(vm.uiState.value.rejectDialog.isVisible)
        assertFalse(vm.uiState.value.isDeleteConfirmVisible)
    }

    @Test
    fun `a refused approval toasts the server's message and frees the buttons`() = runTest {
        val vm = opened()
        repository.verifyResult = Resource.Error("Tidak dapat memverifikasi (E-120004)", code = "E-120004")
        val effects = recordEffects(vm.effect)

        vm.approve()
        advanceUntilIdle()

        assertEquals(
            listOf<AchievementDetailEffect>(
                AchievementDetailEffect.ShowMessage("Tidak dapat memverifikasi (E-120004)", ToastType.ERROR)
            ),
            effects
        )
        assertFalse(vm.uiState.value.isActing)
        assertTrue(vm.uiState.value.canVerify)
        assertEquals(1, repository.detailCalls.size)
    }

    @Test
    fun `an approval another verifier got to first reloads the row and drops the buttons`() = runTest {
        val vm = opened()
        vm.openRejectDialog()
        vm.updateRejectNote("alasan")
        repository.verifyResult = Resource.Error("Prestasi sudah diverifikasi (E-120003)", code = "E-120003")
        repository.detail = Resource.Success(
            achievement(submittedById = "user-other", status = "REJECTED", rejectionNote = "Foto buram")
        )
        val effects = recordEffects(vm.effect)

        vm.submitReject()
        advanceUntilIdle()

        assertEquals(listOf("ach-1", "ach-1"), repository.detailCalls)
        assertEquals(AchievementStatus.REJECTED, vm.uiState.value.achievement?.status)
        assertFalse(vm.uiState.value.canVerify)
        assertFalse(vm.uiState.value.isActing)
        assertFalse(vm.uiState.value.rejectDialog.isVisible)
        assertEquals(
            listOf(
                AchievementDetailEffect.ShowMessage("Prestasi sudah diverifikasi (E-120003)", ToastType.ERROR),
                AchievementDetailEffect.ListChanged
            ),
            effects
        )
    }

    // ---- reject ----

    @Test
    fun `Tolak opens a dialog with an empty note`() = runTest {
        val vm = opened()

        vm.openRejectDialog()

        assertTrue(vm.uiState.value.rejectDialog.isVisible)
        assertEquals("", vm.uiState.value.rejectDialog.note)
    }

    @Test
    fun `a blank note is refused and nothing is sent`() = runTest {
        val vm = opened()
        vm.openRejectDialog()
        vm.updateRejectNote("   \n ")

        vm.submitReject()
        advanceUntilIdle()

        assertEquals("Alasan penolakan wajib diisi", vm.uiState.value.rejectDialog.error)
        assertEquals(emptyList<Any>(), repository.verified)
        assertTrue(vm.uiState.value.rejectDialog.isVisible)
    }

    @Test
    fun `typing clears the refusal`() = runTest {
        val vm = opened()
        vm.openRejectDialog()
        vm.submitReject()

        vm.updateRejectNote("Foto")

        assertNull(vm.uiState.value.rejectDialog.error)
    }

    @Test
    fun `a note over 1000 characters is refused and 1000 is allowed`() = runTest {
        val vm = opened()
        vm.openRejectDialog()

        vm.updateRejectNote("a".repeat(1001))
        vm.submitReject()
        advanceUntilIdle()
        assertEquals("Alasan penolakan maksimal 1000 karakter", vm.uiState.value.rejectDialog.error)
        assertEquals(emptyList<Any>(), repository.verified)

        vm.updateRejectNote("a".repeat(1000))
        vm.submitReject()
        advanceUntilIdle()
        assertEquals(1, repository.verified.size)
    }

    @Test
    fun `the note is sent trimmed with REJECTED and the dialog closes on success`() = runTest {
        val vm = opened()
        repository.verifyResult = Resource.Success(
            achievement(submittedById = "user-other", status = "REJECTED", rejectionNote = "Foto buram")
        )
        val effects = recordEffects(vm.effect)
        vm.openRejectDialog()
        vm.updateRejectNote("  Foto buram \n")

        vm.submitReject()
        advanceUntilIdle()

        assertEquals(listOf(Triple("ach-1", false, "Foto buram" as String?)), repository.verified)
        assertEquals(AchievementStatus.REJECTED, vm.uiState.value.achievement?.status)
        assertEquals("Foto buram", vm.uiState.value.achievement?.rejectionNote)
        assertFalse(vm.uiState.value.rejectDialog.isVisible)
        assertFalse(vm.uiState.value.canVerify)
        assertEquals(
            listOf(
                AchievementDetailEffect.ShowMessage("Prestasi ditolak", ToastType.SUCCESS),
                AchievementDetailEffect.ListChanged
            ),
            effects
        )
    }

    @Test
    fun `a field error on note lands in the dialog and the dialog stays`() = runTest {
        val vm = opened()
        val effects = recordEffects(vm.effect)
        repository.verifyResult = Resource.Error(
            "Catatan terlalu panjang (E-120011)",
            fieldErrors = listOf(FieldError("note", "Catatan terlalu panjang (E-120011)"))
        )
        vm.openRejectDialog()
        vm.updateRejectNote("alasan")

        vm.submitReject()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.rejectDialog.isVisible)
        assertEquals("Catatan terlalu panjang (E-120011)", vm.uiState.value.rejectDialog.error)
        assertEquals(
            listOf<AchievementDetailEffect>(
                AchievementDetailEffect.ShowMessage("Catatan terlalu panjang (E-120011)", ToastType.ERROR)
            ),
            effects
        )
        assertFalse(vm.uiState.value.isActing)
    }

    @Test
    fun `dismissing the dialog discards the note`() = runTest {
        val vm = opened()
        vm.openRejectDialog()
        vm.updateRejectNote("alasan")

        vm.dismissRejectDialog()

        assertEquals(RejectDialogState(), vm.uiState.value.rejectDialog)
    }

    // ---- delete ----

    @Test
    fun `Hapus asks first and sends nothing until confirmed`() = runTest {
        val vm = opened(status = "APPROVED")

        vm.requestDelete()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isDeleteConfirmVisible)
        assertEquals(emptyList<String>(), repository.deleted)

        vm.dismissDelete()
        assertFalse(vm.uiState.value.isDeleteConfirmVisible)
        assertEquals(emptyList<String>(), repository.deleted)
    }

    @Test
    fun `a confirmed deletion sends one Deleted effect carrying the toast`() = runTest {
        val vm = opened()
        val effects = recordEffects(vm.effect)
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("ach-1"), repository.deleted)
        assertEquals(listOf<AchievementDetailEffect>(AchievementDetailEffect.Deleted("Prestasi dihapus")), effects)
        assertFalse(vm.uiState.value.isDeleteConfirmVisible)
        assertFalse(vm.uiState.value.isActing)
    }

    @Test
    fun `a refused deletion toasts the message and stays on the screen`() = runTest {
        val vm = opened()
        repository.deleteResult = Resource.Error("Tidak dapat menghapus (E-120002)")
        val effects = recordEffects(vm.effect)
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(
            listOf<AchievementDetailEffect>(
                AchievementDetailEffect.ShowMessage("Tidak dapat menghapus (E-120002)", ToastType.ERROR)
            ),
            effects
        )
        assertFalse(vm.uiState.value.isActing)
        assertTrue(vm.uiState.value.achievement != null)
    }

    @Test
    fun `deleting a row that is already gone counts as deleted`() = runTest {
        val vm = opened()
        repository.deleteResult = Resource.Error("Data tidak ditemukan (E-100011)", code = "E-100011")
        val effects = recordEffects(vm.effect)
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(
            listOf<AchievementDetailEffect>(AchievementDetailEffect.Deleted("Prestasi sudah dihapus")),
            effects
        )
        assertFalse(vm.uiState.value.isActing)
    }

    @Test
    fun `confirming without having asked sends nothing`() = runTest {
        val vm = opened()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), repository.deleted)
        assertFalse(vm.uiState.value.isActing)
    }

    @Test
    fun `a non-verifier cannot reach the confirmation or the call`() = runTest {
        val vm = opened(asVerifier = false)

        vm.requestDelete()
        vm.confirmDelete()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isDeleteConfirmVisible)
        assertEquals(emptyList<String>(), repository.deleted)
    }

    @Test
    fun `a second confirm while the deletion is in flight sends once`() = runTest {
        val vm = opened()
        repository.actionGate = CompletableDeferred()
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()
        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(1, repository.deleted.size)
    }
}
