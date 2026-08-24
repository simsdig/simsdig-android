package com.android.feature.achievement.ui.create

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UserRepository
import com.android.feature.achievement.FakeAchievementRepository
import com.android.feature.achievement.SELF_ID
import com.android.feature.achievement.currentUser
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.domain.usecase.UpdateAchievementUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * The rules CR-727 tightened, as the form enforces them: the photo is required to file and
 * unremovable afterwards, the certificate is optional and clearable by a verifier only, and the
 * date has to fall inside the three-year window.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementCreateViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAchievementRepository()
    private val today = LocalDate.of(2026, 8, 21)

    /** The one thing the form reads off the session; the rest of that interface is inert here. */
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

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AchievementCreateViewModel(
        createAchievementUseCase = CreateAchievementUseCase(repository),
        updateAchievementUseCase = UpdateAchievementUseCase(repository),
        getAchievementDetailUseCase = GetAchievementDetailUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
        getTeamMemberCandidatesUseCase = GetTeamMemberCandidatesUseCase(repository),
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(mockk(relaxed = true)),
        sessionRepository = session,
        uploadOkHttpClient = OkHttpClient(),
        today = { today }
    )

    /** Filled in far enough that only the field under test can still fail validation. */
    private fun AchievementCreateViewModel.fillValidForm() {
        updateParticipantType(ParticipantType.INDIVIDUAL)
        updateType(AchievementType.SAINS)
        updateLevel(AchievementLevel.PROVINSI)
        updateName("Juara 1 OSN Provinsi")
        updateOrganizer("Dinas Pendidikan Provinsi")
        updateRank("1")
        selectDate("2026-05-10")
    }

    // ---- the documentation photo ----

    @Test
    fun `filing without a photo is blocked before any request leaves the device`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.fillValidForm()
        vm.submit()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.created)
        assertEquals("Foto prestasi wajib diunggah", vm.uiState.value.formErrors.photo)
    }

    @Test
    fun `the certificate is not required to file - it wrongly was before CR-727`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.fillValidForm()
        vm.submit()
        advanceUntilIdle()

        // The photo is the only thing standing in the way; the missing certificate is not an error.
        assertNull(vm.uiState.value.formErrors.attachment)
    }

    @Test
    fun `an edit offers no way to clear the photo, and cannot reach that state either`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canClearPhoto)

        vm.removePhoto()

        assertEquals("uploads/foto.jpg", vm.uiState.value.formState.photoKey)
    }

    @Test
    fun `an old record with no stored photo is still editable and saveable`() = runTest {
        repository.detail = Resource.Success(storedAchievement(photoKey = null, photoUrl = null))
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.updated.size)
        // Absent, not null: the server rejects an explicit null and would strand the row.
        assertNull(repository.updated.single().photoKey)
        assertNull(vm.uiState.value.formErrors.photo)
    }

    @Test
    fun `an untouched photo is left out of the edit rather than restated`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertNull(repository.updated.single().photoKey)
    }

    // ---- the certificate attachment ----

    @Test
    fun `a participant is not offered the certificate's remove control`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canClearAttachment)

        vm.removeAttachment()

        assertEquals("uploads/sertifikat.pdf", vm.uiState.value.formState.attachmentKey)
    }

    @Test
    fun `a verifier is offered it, and clearing sends the explicit null`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        grant("verify:achievement")
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canClearAttachment)

        vm.removeAttachment()
        vm.submit()
        advanceUntilIdle()

        assertEquals(
            UpdateAchievement.AttachmentEdit.Clear,
            repository.updated.single().attachmentKey
        )
    }

    @Test
    fun `a record carrying no certificate leaves the control on offer to anyone`() = runTest {
        repository.detail =
            Resource.Success(storedAchievement(attachmentKey = null, attachmentUrl = null))
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canClearAttachment)

        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.updated.size)
    }

    @Test
    fun `an untouched certificate is left out of the edit`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            UpdateAchievement.AttachmentEdit.Unchanged,
            repository.updated.single().attachmentKey
        )
    }

    // ---- the date window ----

    @Test
    fun `a date older than three years is refused`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.selectDate("2019-05-01")

        assertNotNull(vm.uiState.value.formErrors.date)
    }

    @Test
    fun `the oldest day inside the window is accepted`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.selectDate("2023-08-21")

        assertNull(vm.uiState.value.formErrors.date)
    }

    @Test
    fun `a stored date outside the window does not block an edit that leaves it alone`() = runTest {
        repository.detail = Resource.Success(storedAchievement(date = "2019-05-01T00:00:00.000Z"))
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        // What the window binds is the value being written, and this edit writes the stored one
        // back untouched — exactly the exception CR-727 carved out for pre-existing rows.
        assertEquals(1, repository.updated.size)
        assertNull(vm.uiState.value.formErrors.date)
    }

    // ---- server refusals ----

    @Test
    fun `a refusal naming a field lands on that field, not only in the toast`() = runTest {
        val refusal = "Hanya verifikator yang dapat menghapus lampiran sertifikat (E-120006)"
        repository.detail = Resource.Success(storedAchievement())
        repository.updateResult = Resource.Error(
            message = refusal,
            fieldErrors = listOf(FieldError("attachmentKey", refusal))
        )
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(refusal, vm.uiState.value.formErrors.attachment)
    }

    // ---- prefill ----

    @Test
    fun `an edit opens on the stored record, with self left out of the team picker`() = runTest {
        repository.detail = Resource.Success(
            storedAchievement(
                participantType = "GROUP",
                members = listOf(
                    AchievementMember(id = SELF_ID, name = "Fauzan"),
                    AchievementMember(id = "user-2", name = "Rani")
                )
            )
        )
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        val form = vm.uiState.value.formState
        assertEquals(ParticipantType.TEAM, form.participantType)
        assertEquals(listOf("user-2"), form.members)
        assertEquals("Juara 1 OSN", form.name)
        assertEquals("2026-05-10", form.date)
        assertEquals("1", form.rank)
        assertTrue(vm.uiState.value.mode.isEdit)
    }

    @Test
    fun `a record that cannot be read renders the refusal instead of an empty form`() = runTest {
        repository.detail = Resource.Error("Prestasi tidak ditemukan atau sudah dihapus.")
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        assertEquals("Prestasi tidak ditemukan atau sudah dihapus.", vm.uiState.value.loadError)
        assertFalse(vm.uiState.value.isLoadingRecord)
    }

    private fun storedAchievement(
        participantType: String = "INDIVIDUAL",
        members: List<AchievementMember> = listOf(AchievementMember(id = SELF_ID, name = "Fauzan")),
        date: String = "2026-05-10T00:00:00.000Z",
        photoKey: String? = "uploads/foto.jpg",
        photoUrl: String? = "https://cdn.test/foto.jpg",
        attachmentKey: String? = "uploads/sertifikat.pdf",
        attachmentUrl: String? = "https://cdn.test/sertifikat.pdf"
    ) = Achievement(
        id = "ach-1",
        name = "Juara 1 OSN",
        participantType = participantType,
        members = members,
        type = "SAINS",
        level = "PROVINSI",
        date = date,
        organizer = "Dinas Pendidikan Provinsi",
        rank = 1,
        photoUrl = photoUrl,
        photoKey = photoKey,
        attachmentUrl = attachmentUrl,
        attachmentKey = attachmentKey,
        submittedById = SELF_ID,
        status = "PENDING"
    )
}
