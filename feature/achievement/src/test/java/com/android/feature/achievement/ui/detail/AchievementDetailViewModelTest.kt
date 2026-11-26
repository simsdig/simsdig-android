package com.android.feature.achievement.ui.detail

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UserRepository
import com.android.feature.achievement.FakeAchievementRepository
import com.android.feature.achievement.SELF_ID
import com.android.feature.achievement.achievement
import com.android.feature.achievement.currentUser
import com.android.feature.achievement.data.repository.AchievementErrors
import com.android.feature.achievement.domain.usecase.DeleteAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.VerifyAchievementUseCase
import com.android.feature.achievement.recordEffects
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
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
 * Who is offered the edit entry point on one achievement, and what a refused read leaves on screen.
 *
 * `canEdit` mirrors three server rules rather than guessing: a verifier may amend anything, and
 * everyone else may amend only their own submission, only while it is not already `APPROVED`
 * (`E-120001`), and never a school-level award (`E-120007`). The point of mirroring them is to not
 * offer a form whose save is already known to fail — so each clause is pinned separately, and so is
 * the case the three of them together get wrong if the grant is read once instead of watched.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAchievementRepository()

    /** The one thing this screen reads off the session; the rest of that interface is inert here. */
    private val ability = MutableStateFlow(Ability.EMPTY)

    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    private val userRepository: UserRepository = mockk(relaxed = true) {
        coEvery { getCurrentUser(any()) } returns Resource.Success(currentUser())
    }

    private fun grant(vararg permissions: String) {
        ability.value = Ability.from(permissions.toList())
    }

    /**
     * The error path logs what it saw, and `android.util.Log` is a throwing stub on the JVM test
     * classpath — so a refusal would fail at the diagnostic rather than at the assertion.
     */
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

    // ---- loading the row ----

    @Test
    fun `the row is read by its id and rendered`() = runTest {
        repository.detail = Resource.Success(achievement())
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertEquals(listOf("ach-1"), repository.detailCalls)
        assertEquals("Juara 1 OSN", vm.uiState.value.achievement?.name)
        assertEquals("10 Mei 2026", vm.uiState.value.achievement?.date)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.isForbidden)
    }

    // ---- canEdit ----

    @Test
    fun `a submitter may amend their own pending achievement`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = SELF_ID, status = "PENDING"))
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canEdit)
    }

    /** Core locks an approved achievement against its own reporter (`E-120001`). */
    @Test
    fun `an approved achievement is closed to the person who filed it`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = SELF_ID, status = "APPROVED"))
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit)
    }

    @Test
    fun `the approved check does not hinge on the server's casing`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = SELF_ID, status = "approved"))
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit)
    }

    @Test
    fun `someone else's achievement is not editable by a participant`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = "user-other"))
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit)
    }

    /** A school award is a verifier's record; Core refuses anyone else with `E-120007`. */
    @Test
    fun `a school award is never editable by the account that appears to have filed it`() = runTest {
        repository.detail = Resource.Success(
            achievement(submittedById = SELF_ID, participantType = "SCHOOL", members = emptyList())
        )
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit)
    }

    /**
     * `submittedById` is null once the submitter's account is deleted, which leaves a verifier as the
     * only one who may still touch the row — and nobody else, since there is no owner left to match.
     */
    @Test
    fun `a record whose submitter is gone is a verifier's alone`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = null))

        val participant = viewModel()
        participant.loadDetail("ach-1")
        advanceUntilIdle()
        assertFalse(participant.uiState.value.canEdit)

        grant("verify:achievement")
        val verifier = viewModel()
        verifier.loadDetail("ach-1")
        advanceUntilIdle()
        assertTrue(verifier.uiState.value.canEdit)
    }

    @Test
    fun `a verifier may amend anything, approved and school-level included`() = runTest {
        repository.detail = Resource.Success(
            achievement(
                submittedById = "user-other",
                participantType = "SCHOOL",
                members = emptyList(),
                status = "APPROVED"
            )
        )
        grant("verify:achievement")
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canEdit)
    }

    /**
     * The session is watched rather than read once. The ability flow is populated from the session
     * read, which may well land after the row does — and a `canEdit` derived only at load time would
     * then leave a verifier looking at a screen with no way in.
     */
    @Test
    fun `a grant that arrives after the row still opens the edit entry point`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = "user-other", status = "APPROVED"))
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canEdit)

        grant("verify:achievement")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canEdit)
    }

    @Test
    fun `losing the grant while the screen is open withdraws it again`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = "user-other", status = "APPROVED"))
        grant("verify:achievement")
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canEdit)

        grant()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit)
    }

    @Test
    fun `nothing is editable before a row has loaded`() = runTest {
        val vm = viewModel()
        grant("verify:achievement")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit)
    }

    // ---- the edit entry point ----

    @Test
    fun `opening the edit form carries the id that was loaded`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = SELF_ID))
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        vm.editAchievement()
        advanceUntilIdle()

        assertEquals(listOf(AchievementDetailEffect.NavigateToEdit("ach-1")), effects)
    }

    @Test
    fun `a reader who may not edit is navigated nowhere`() = runTest {
        repository.detail = Resource.Success(achievement(submittedById = "user-other"))
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        vm.editAchievement()
        advanceUntilIdle()

        assertEquals(emptyList<AchievementDetailEffect>(), effects)
    }

    @Test
    fun `no id has loaded means nowhere to navigate either`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.editAchievement()
        advanceUntilIdle()

        assertEquals(emptyList<AchievementDetailEffect>(), effects)
    }

    @Test
    fun `the back action leaves the screen`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.navigateBack()
        advanceUntilIdle()

        assertEquals(listOf(AchievementDetailEffect.NavigateBack), effects)
    }

    // ---- refusals ----

    /**
     * A permission refusal is not an empty-handed one. `isForbidden` is what lets the screen say the
     * row is out of reach instead of saying it does not exist — a participant told "tidak ditemukan"
     * concludes their own achievement was deleted.
     */
    @Test
    fun `a refusal on a row that exists is marked as one`() = runTest {
        repository.detail = Resource.Error("${AchievementErrors.DETAIL_FORBIDDEN} (E-120009)")
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isForbidden)
        assertEquals("${AchievementErrors.DETAIL_FORBIDDEN} (E-120009)", vm.uiState.value.error)
        assertFalse(vm.uiState.value.canEdit)
    }

    @Test
    fun `a row that really is gone is not marked forbidden`() = runTest {
        repository.detail = Resource.Error("${AchievementErrors.DETAIL_NOT_FOUND} (E-100011)")
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isForbidden)
        assertEquals("${AchievementErrors.DETAIL_NOT_FOUND} (E-100011)", vm.uiState.value.error)
    }

    /**
     * The row is taken off the screen with it. Leaving the previously loaded achievement visible
     * under an error would show a reader a record the server has just said is not theirs.
     */
    @Test
    fun `a refused refresh clears the achievement that was on screen`() = runTest {
        repository.detail = Resource.Success(achievement())
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.achievement != null)

        repository.detail = Resource.Error("${AchievementErrors.DETAIL_FORBIDDEN} (E-120009)")
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.achievement)
        assertFalse(vm.uiState.value.canEdit)
    }

    /**
     * A refresh is the one failure that has to announce itself: the reader is looking at content
     * that is still on screen, so an error written only into the state lands invisibly behind it.
     * The first load deliberately does not toast — the error *is* the screen at that point.
     */
    @Test
    fun `only a refused refresh toasts, the first refusal does not`() = runTest {
        repository.detail = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        assertEquals(emptyList<AchievementDetailEffect>(), effects)

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(AchievementDetailEffect.ShowToast("Masalah koneksi internet")), effects)
    }

    @Test
    fun `a refresh before anything has loaded asks for nothing`() = runTest {
        val vm = viewModel()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), repository.detailCalls)
    }

    @Test
    fun `a refresh re-reads the same row rather than a cached copy of it`() = runTest {
        repository.detail = Resource.Success(achievement())
        val vm = viewModel()

        vm.loadDetail("ach-1")
        advanceUntilIdle()
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("ach-1", "ach-1"), repository.detailCalls)
        assertFalse(vm.uiState.value.isRefreshing)
    }
}
