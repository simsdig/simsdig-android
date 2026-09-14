package com.android.feature.extracurricular.ui.detail

import androidx.lifecycle.ViewModel
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.extracurricular.ADVISOR_ID
import com.android.feature.extracurricular.CLUB_ID
import com.android.feature.extracurricular.CLUB_SLUG
import com.android.feature.extracurricular.FakeExtracurricularRepository
import com.android.feature.extracurricular.FakeUserRepository
import com.android.feature.extracurricular.InMemoryPreferences
import com.android.feature.extracurricular.USER_ID
import com.android.feature.extracurricular.club
import com.android.feature.extracurricular.clubTest
import com.android.feature.extracurricular.currentUser
import com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences
import com.android.feature.extracurricular.membership
import com.android.feature.extracurricular.record
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularDetailUseCase
import com.android.feature.extracurricular.domain.usecase.GetMembershipStatusUseCase
import com.android.feature.extracurricular.domain.usecase.JoinExtracurricularUseCase
import com.android.feature.extracurricular.ui.JoinState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The club page a student reads and a pembina arrives at from their own list.
 *
 * Two questions decide everything it shows, and both are answered from more than one place. "May I
 * apply?" is a literal `submit:extracurricular` grant, so an admin holding `manage:all` is refused
 * by the server and must not be offered the button. "May I manage this?" is identity *and*
 * permission, and the student projection says nothing about ownership at all — which is why a null
 * `advisorId` closes the door rather than opening it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtracurricularDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExtracurricularRepository()
    private val users = FakeUserRepository()
    private val preferences = ExtracurricularJoinPreferences(InMemoryPreferences())
    private val session = mockk<SessionRepository>()
    private val built = mutableListOf<ViewModel>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(vararg permissions: String): ExtracurricularDetailViewModel {
        every { session.getAbilityFlow() } returns flowOf(Ability.from(permissions.toList()))
        return ExtracurricularDetailViewModel(
            getDetail = GetExtracurricularDetailUseCase(repository),
            joinExtracurricular = JoinExtracurricularUseCase(repository),
            getMembershipStatus = GetMembershipStatusUseCase(repository),
            getCurrentUser = GetCurrentUserUseCase(users),
            joinPreferences = preferences,
            sessionRepository = session,
        ).also { built += it }
    }

    private fun ExtracurricularDetailEffect.toast(): ExtracurricularDetailEffect.ShowToast =
        this as ExtracurricularDetailEffect.ShowToast

    // ---------- load ----------

    @Test
    fun `opening a club reads it by slug and by id`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertEquals(CLUB_SLUG to CLUB_ID, repository.detailCalls.single())
        assertEquals(CLUB_ID, vm.uiState.value.detail?.id)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a blank slug is not a club`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")

        vm.load("   ")
        advanceUntilIdle()

        assertTrue(repository.detailCalls.isEmpty())
    }

    /** The id is remembered, so a reload that was given none still reaches the advisor's route. */
    @Test
    fun `an id given once is kept for every reload afterwards`() = clubTest(built) {
        val vm = viewModel("own:extracurricular")
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        vm.load(CLUB_SLUG)
        advanceUntilIdle()
        vm.retry()
        advanceUntilIdle()

        assertEquals(3, repository.detailCalls.size)
        assertTrue(repository.detailCalls.all { it == CLUB_SLUG to CLUB_ID })
    }

    @Test
    fun `retry before anything has loaded does nothing at all`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")

        vm.retry()
        advanceUntilIdle()

        assertTrue(repository.detailCalls.isEmpty())
    }

    /** A reload keeps the page it is replacing on screen rather than flashing a spinner over it. */
    @Test
    fun `a reload leaves the club that is already showing in place`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        repository.detailAnswer = { Resource.Success(club(title = "Basket Putri")) }
        vm.retry()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("Basket Putri", vm.uiState.value.detail?.title)
    }

    @Test
    fun `a failed read with nothing on screen shows the error card`() = clubTest(built) {
        repository.detailAnswer = { Resource.Error("Ekstrakurikuler tidak ditemukan") }
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG)
        advanceUntilIdle()

        assertEquals("Ekstrakurikuler tidak ditemukan", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
    }

    @Test
    fun `a failed reload behind a loaded club is not an error card`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.retry()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertFalse("the club is still on screen", vm.uiState.value.showError)
    }

    // ---------- access ----------

    @Test
    fun `applying is a literal grant, which a manage-all admin does not hold`() = clubTest(built) {
        val student = viewModel("submit:extracurricular")
        student.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()
        assertTrue(student.uiState.value.canJoin)

        repository.detailCalls.clear()
        val admin = viewModel("manage:all")
        admin.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()
        assertFalse("the server 403s POST .../join for them", admin.uiState.value.canJoin)
    }

    /**
     * A null `advisorId` is the student projection saying nothing about ownership, which is not the
     * same as saying nobody owns it — so it closes the management door rather than opening it.
     */
    @Test
    fun `a club that does not say who advises it cannot be managed`() = clubTest(built) {
        users.answer = { Resource.Success(currentUser(id = ADVISOR_ID)) }
        repository.detailAnswer = { Resource.Success(club(advisorId = null)) }
        val vm = viewModel("own:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canManage)
    }

    @Test
    fun `the club's own pembina may manage it`() = clubTest(built) {
        users.answer = { Resource.Success(currentUser(id = ADVISOR_ID)) }
        val vm = viewModel("own:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canManage)
    }

    @Test
    fun `a pembina of some other club may not manage this one`() = clubTest(built) {
        users.answer = { Resource.Success(currentUser(id = "advisor-2")) }
        val vm = viewModel("own:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canManage)
    }

    /** Managing goes through CASL, so `manage:all` reaches every club whoever advises it. */
    @Test
    fun `an admin manages every club, and even one that names no advisor`() = clubTest(built) {
        repository.detailAnswer = { Resource.Success(club(advisorId = null)) }
        val vm = viewModel("manage:all")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canManage)
    }

    @Test
    fun `nothing is manageable before a club has been read`() = clubTest(built) {
        val vm = viewModel("manage:all")

        advanceUntilIdle()

        assertFalse(vm.uiState.value.canManage)
    }

    // ---------- the join bar ----------

    @Test
    fun `the join bar is for someone who may apply or already has`() = clubTest(built) {
        val ui = ExtracurricularDetailUiState()

        assertFalse("a pembina has nothing to read there", ui.showJoinBar)
        assertTrue(ui.copy(canJoin = true).showJoinBar)
        assertTrue(ui.copy(joinState = JoinState.Rejected).showJoinBar)
        assertTrue(ui.copy(joinState = JoinState.Joined).showJoinBar)
    }

    @Test
    fun `the detail error card is only for a screen with nothing on it`() {
        val ui = ExtracurricularDetailUiState(error = "Gagal memuat")

        assertTrue(ui.showError)
        assertFalse(ui.copy(isLoading = true).showError)
        assertFalse(ui.copy(detail = club()).showError)
        assertFalse(ExtracurricularDetailUiState().showError)
    }

    // ---------- confirmApply ----------

    @Test
    fun `the confirmation sheet opens and closes on its own`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")

        vm.onApplyClick()
        assertTrue(vm.uiState.value.showConfirm)

        vm.dismissConfirm()
        assertFalse(vm.uiState.value.showConfirm)
    }

    /**
     * The sheet outlives the tap that opened it, so a permission that narrowed underneath it would
     * otherwise send a request the server refuses. Rechecked here, not only at the button.
     */
    @Test
    fun `confirming without permission closes the sheet and sends nothing`() = clubTest(built) {
        val vm = viewModel("manage:all")
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        vm.onApplyClick()
        vm.confirmApply()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showConfirm)
        assertTrue(repository.joinCalls.isEmpty())
    }

    @Test
    fun `confirming before the club has loaded sends nothing`() = clubTest(built) {
        val vm = viewModel("submit:extracurricular")
        advanceUntilIdle()

        vm.confirmApply()
        advanceUntilIdle()

        assertTrue(repository.joinCalls.isEmpty())
    }

    @Test
    fun `an accepted application is reported as awaiting the pembina`() = clubTest(built) {
        repository.membershipStatusAnswer = { Resource.Success(membership(status = MemberStatus.PENDING)) }
        val vm = viewModel("submit:extracurricular")
        val effects = record(vm.effect)
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        vm.confirmApply()
        advanceUntilIdle()

        assertEquals(listOf(CLUB_ID), repository.joinCalls)
        assertEquals(JoinState.Pending, vm.uiState.value.joinState)
        assertFalse(vm.uiState.value.isJoining)
        assertEquals(
            listOf(
                ExtracurricularDetailEffect.ShowToast(
                    "Pengajuan terkirim. Menunggu persetujuan pembina.",
                    isError = false,
                )
            ),
            effects,
        )
        assertEquals(MemberStatus.PENDING, preferences.getStatus(USER_ID, CLUB_ID))
    }

    @Test
    fun `a club that admits you straight away says so`() = clubTest(built) {
        repository.joinAnswer = { Resource.Success(JoinOutcome.Applied(MemberStatus.APPROVED)) }
        repository.membershipStatusAnswer = {
            Resource.Success(membership(status = MemberStatus.APPROVED))
        }
        val vm = viewModel("submit:extracurricular")
        val effects = record(vm.effect)
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        vm.confirmApply()
        advanceUntilIdle()

        assertEquals(JoinState.Joined, vm.uiState.value.joinState)
        assertTrue(effects.map { it.toast().message }.contains("Kamu berhasil bergabung."))
    }

    /**
     * 409 says a row already exists but not which one, so PENDING is only a placeholder — the `me`
     * refetch behind it is what settles the button on the status the server actually holds.
     */
    @Test
    fun `a second application settles on the status the server really holds`() = clubTest(built) {
        repository.joinAnswer = { Resource.Success(JoinOutcome.AlreadyApplied) }
        repository.membershipStatusAnswer = {
            Resource.Success(membership(status = MemberStatus.REJECTED, rejectionNote = "Kuota penuh"))
        }
        val vm = viewModel("submit:extracurricular")
        val effects = record(vm.effect)
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        vm.confirmApply()
        advanceUntilIdle()

        assertEquals(JoinState.Rejected, vm.uiState.value.joinState)
        assertEquals("Kuota penuh", vm.uiState.value.rejectionNote)
        assertTrue(
            effects.map { it.toast().message }
                .contains("Kamu sudah mengajukan atau terdaftar di ekskul ini."),
        )
        assertEquals(MemberStatus.REJECTED, preferences.getStatus(USER_ID, CLUB_ID))
    }

    @Test
    fun `a refused application leaves the button where it was`() = clubTest(built) {
        repository.joinAnswer = { Resource.Error("Kuota penuh") }
        val vm = viewModel("submit:extracurricular")
        val effects = record(vm.effect)
        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        vm.confirmApply()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isJoining)
        assertEquals(JoinState.Idle, vm.uiState.value.joinState)
        assertEquals(
            listOf(ExtracurricularDetailEffect.ShowToast("Kuota penuh", isError = true)),
            effects,
        )
        assertNull(preferences.getStatus(USER_ID, CLUB_ID))
    }

    // ---------- membership ----------

    /**
     * The recorded outcome is applied before the network call so the right state is on screen
     * immediately, rather than flashing "Ajukan Bergabung" and then correcting itself.
     */
    @Test
    fun `the recorded status is shown before the server answers`() = clubTest(built) {
        preferences.setStatus(USER_ID, CLUB_ID, MemberStatus.APPROVED)
        val gate = CompletableDeferred<Unit>()
        repository.membershipStatusGate = gate
        repository.membershipStatusAnswer = { Resource.Success(membership(status = MemberStatus.PENDING)) }
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()
        assertEquals("what the device remembers stands in", JoinState.Joined, vm.uiState.value.joinState)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals("and the server corrects it", JoinState.Pending, vm.uiState.value.joinState)
    }

    /** An authoritative "not a member at all" drops the stale local record with it. */
    @Test
    fun `a membership the server does not know about is forgotten locally too`() = clubTest(built) {
        preferences.setStatus(USER_ID, CLUB_ID, MemberStatus.REJECTED)
        repository.membershipStatusAnswer = { Resource.Success(null) }
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertEquals(JoinState.Idle, vm.uiState.value.joinState)
        assertNull(vm.uiState.value.rejectionNote)
        assertNull(preferences.getStatus(USER_ID, CLUB_ID))
    }

    /** A 403 (a pembina) or no connection leaves the recorded value standing rather than blanking it. */
    @Test
    fun `a failed membership read leaves the recorded value standing`() = clubTest(built) {
        preferences.setStatus(USER_ID, CLUB_ID, MemberStatus.APPROVED)
        repository.membershipStatusAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertEquals(JoinState.Joined, vm.uiState.value.joinState)
        assertEquals(MemberStatus.APPROVED, preferences.getStatus(USER_ID, CLUB_ID))
    }

    @Test
    fun `a rejection carries the pembina's reason onto the page`() = clubTest(built) {
        repository.membershipStatusAnswer = {
            Resource.Success(membership(status = MemberStatus.REJECTED, rejectionNote = "Kuota penuh"))
        }
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertEquals(JoinState.Rejected, vm.uiState.value.joinState)
        assertEquals("Kuota penuh", vm.uiState.value.rejectionNote)
    }

    /** With no signed-in user there is no key to read a recorded outcome under, so none is read. */
    @Test
    fun `no signed-in user means no membership lookup at all`() = clubTest(built) {
        users.answer = { Resource.Error("Sesi telah berakhir") }
        val vm = viewModel("submit:extracurricular")

        vm.load(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertTrue(repository.membershipStatusCalls.isEmpty())
        assertEquals(JoinState.Idle, vm.uiState.value.joinState)
    }
}
