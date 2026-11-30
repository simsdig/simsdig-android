package com.android.feature.achievement.ui.create

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.UploadRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UserRepository
import com.android.feature.achievement.FakeAchievementRepository
import com.android.feature.achievement.SELF_ID
import com.android.feature.achievement.achievement
import com.android.feature.achievement.currentUser
import com.android.feature.achievement.foreignIndividual
import com.android.feature.achievement.foreignTeam
import com.android.feature.achievement.foreignTeamSubmittedBySecond
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.domain.usecase.UpdateAchievementUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * A verifier amending a record they are not a member of.
 *
 * The form normally treats the signed-in user as an implicit member: hidden from the picker, always
 * added on save. For someone editing another person's record that would write them in as a
 * participant and drop the real one the moment the type or the members change — so there, nobody is
 * implicit and the record's own members are what the save carries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementCreateViewModelForeignRecordTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAchievementRepository()

    private val ability = MutableStateFlow(Ability.from(listOf("verify:achievement")))

    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    private val userRepository: UserRepository = mockk(relaxed = true) {
        coEvery { getCurrentUser(any()) } returns Resource.Success(currentUser())
    }

    private val uploadRepository: UploadRepository = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository.candidatesResult = Resource.Success(
            listOf(
                TeamMemberCandidate(SELF_ID, "Fauzan"),
                TeamMemberCandidate("owner", "Aulia"),
                TeamMemberCandidate("mate", "Bima"),
                TeamMemberCandidate("other", "Citra")
            )
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AchievementCreateViewModel(
        createAchievementUseCase = CreateAchievementUseCase(repository),
        updateAchievementUseCase = UpdateAchievementUseCase(repository),
        getAchievementDetailUseCase = GetAchievementDetailUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
        getTeamMemberCandidatesUseCase = GetTeamMemberCandidatesUseCase(repository),
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
        sessionRepository = session,
        uploadOkHttpClient = OkHttpClient(),
        today = { LocalDate.of(2026, 8, 21) }
    )

    private suspend fun TestScope.opened(
        record: Achievement
    ): AchievementCreateViewModel {
        repository.detail = Resource.Success(record)
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `there is no implicit self, the members are the record's and the editor can be picked`() = runTest {
        val vm = opened(foreignTeam())

        val state = vm.uiState.value
        assertFalse(state.hasImplicitSelf)
        assertEquals(listOf("owner", "mate"), state.formState.members)
        assertTrue(state.memberCandidates.any { it.value == SELF_ID })
    }

    @Test
    fun `an edit of one's own record keeps self implicit and out of the picker`() = runTest {
        val vm = opened(achievement(participantType = "GROUP", members = listOf(
            AchievementMember(id = SELF_ID, name = "Fauzan"),
            AchievementMember(id = "mate", name = "Bima")
        )))

        assertTrue(vm.uiState.value.hasImplicitSelf)
        assertEquals(listOf("mate"), vm.uiState.value.formState.members)
        assertFalse(vm.uiState.value.memberCandidates.any { it.value == SELF_ID })
    }

    @Test
    fun `a school record keeps the ordinary rules`() = runTest {
        val vm = opened(achievement(participantType = "SCHOOL", members = emptyList()))

        assertTrue(vm.uiState.value.hasImplicitSelf)
        assertFalse(vm.uiState.value.memberCandidates.any { it.value == SELF_ID })
    }

    @Test
    fun `an untouched edit sends no members and does not add the editor`() = runTest {
        for (record in listOf(foreignIndividual(), foreignTeam())) {
            repository.updated.clear()
            val vm = opened(record)

            vm.submit()
            advanceUntilIdle()

            assertEquals(1, repository.updated.size)
            assertNull(repository.updated.single().memberIds)
        }
    }

    @Test
    fun `changing something else leaves the members alone`() = runTest {
        val vm = opened(foreignIndividual())

        vm.updateType(AchievementType.SENI)
        vm.submit()
        advanceUntilIdle()

        assertNull(repository.updated.single().memberIds)
    }

    @Test
    fun `an individual record turned into a team needs two members and keeps its owner`() = runTest {
        val vm = opened(foreignIndividual())
        vm.updateParticipantType(ParticipantType.TEAM)

        vm.submit()
        advanceUntilIdle()
        assertEquals("Pilih minimal 2 anggota tim", vm.uiState.value.formErrors.members)
        assertTrue(repository.updated.isEmpty())

        vm.updateMembers(listOf("owner", "other"))
        vm.submit()
        advanceUntilIdle()
        assertEquals(listOf("owner", "other"), repository.updated.single().memberIds)
    }

    @Test
    fun `a team record turned into an individual keeps its submitter, not the editor`() = runTest {
        val vm = opened(foreignTeamSubmittedBySecond())
        vm.updateParticipantType(ParticipantType.INDIVIDUAL)

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("mate"), repository.updated.single().memberIds)
    }

    @Test
    fun `a team record whose submitter is first keeps that first member`() = runTest {
        val vm = opened(foreignTeam())
        vm.updateParticipantType(ParticipantType.INDIVIDUAL)

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("owner"), repository.updated.single().memberIds)
    }

    @Test
    fun `a foreign team cut down to one member fails validation`() = runTest {
        val vm = opened(foreignTeam())
        vm.updateMembers(listOf("owner"))

        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih minimal 2 anggota tim", vm.uiState.value.formErrors.members)
        assertTrue(repository.updated.isEmpty())
    }

    @Test
    fun `a team's members can be changed without the editor joining`() = runTest {
        val vm = opened(foreignTeam())
        vm.updateMembers(listOf("owner", "mate", "other"))

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("owner", "mate", "other"), repository.updated.single().memberIds)
    }

    @Test
    fun `a school record turned into an individual one becomes the editor's, as before`() = runTest {
        val vm = opened(achievement(participantType = "SCHOOL", members = emptyList()))
        vm.updateParticipantType(ParticipantType.INDIVIDUAL)

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf(SELF_ID), repository.updated.single().memberIds)
    }

    @Test
    fun `a school record turned into a team by a verifier makes the verifier a member, as on create`() = runTest {
        val vm = opened(achievement(participantType = "SCHOOL", members = emptyList()))
        vm.updateParticipantType(ParticipantType.TEAM)
        vm.updateMembers(listOf("other"))

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf(SELF_ID, "other"), repository.updated.single().memberIds)
    }
}
