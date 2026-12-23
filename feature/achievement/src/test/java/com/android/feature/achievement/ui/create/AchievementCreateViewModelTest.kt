package com.android.feature.achievement.ui.create

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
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
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.domain.usecase.UpdateAchievementUseCase
import com.android.feature.achievement.recordEffects
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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

    /**
     * The presigned half of an upload. Relaxed by default — most of these tests never stage a file —
     * and stubbed explicitly by the two that follow the upload through to its failure.
     */
    private val uploadRepository: UploadRepository = mockk(relaxed = true)

    private fun grant(vararg permissions: String) {
        ability.value = Ability.from(permissions.toList())
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(uploadClient: OkHttpClient = OkHttpClient()) = AchievementCreateViewModel(
        createAchievementUseCase = CreateAchievementUseCase(repository),
        updateAchievementUseCase = UpdateAchievementUseCase(repository),
        getAchievementDetailUseCase = GetAchievementDetailUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
        getTeamMemberCandidatesUseCase = GetTeamMemberCandidatesUseCase(repository),
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
        sessionRepository = session,
        uploadOkHttpClient = uploadClient,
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

    // ---- who may record a school award (CR-732) ----

    @Test
    fun `Sekolah is not on offer to a submitter at all`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        // Filtered out rather than shown and refused: a school award has no individual winner to
        // file it, so offering it to a self-reporter only ever produces E-120007.
        assertEquals(
            listOf(ParticipantType.INDIVIDUAL, ParticipantType.TEAM),
            vm.uiState.value.participantTypeOptions.map { it.value }
        )
    }

    @Test
    fun `the option appears when the grant lands, not only on the next navigation`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canRecordSchoolAchievement)

        grant("verify:achievement")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canRecordSchoolAchievement)
        assertTrue(vm.uiState.value.participantTypeOptions.any { it.value == ParticipantType.SCHOOL })
    }

    /** The dropdown must never show a value it no longer lists. */
    @Test
    fun `losing the grant clears a school award already picked`() = runTest {
        grant("verify:achievement")
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateParticipantType(ParticipantType.SCHOOL)
        assertEquals(ParticipantType.SCHOOL, vm.uiState.value.formState.participantType)

        grant()
        advanceUntilIdle()

        assertNull(vm.uiState.value.formState.participantType)
    }

    @Test
    fun `losing the grant leaves any other pick where it was`() = runTest {
        grant("verify:achievement")
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()
        vm.updateParticipantType(ParticipantType.TEAM)

        grant()
        advanceUntilIdle()

        assertEquals(ParticipantType.TEAM, vm.uiState.value.formState.participantType)
    }

    // ---- the validation branches the rules above do not reach ----

    /** Belt to the filtered dropdown's braces: Core refuses this outright with `E-120007`. */
    @Test
    fun `a school award from a submitter never leaves the device`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.fillValidForm()
        vm.updateParticipantType(ParticipantType.SCHOOL)
        vm.submit()
        advanceUntilIdle()

        assertEquals(
            "Hanya verifikator yang dapat mencatat prestasi sekolah",
            vm.uiState.value.formErrors.participantType
        )
        assertEquals(emptyList<Any>(), repository.created)
    }

    /** Core requires a GROUP achievement to name two people, and self is always one of them. */
    @Test
    fun `a team submission with nobody else picked is refused before it is sent`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.fillValidForm()
        vm.updateParticipantType(ParticipantType.TEAM)
        vm.submit()
        advanceUntilIdle()

        assertEquals("Pilih minimal 1 anggota tim lainnya", vm.uiState.value.formErrors.members)
        assertEquals(emptyList<Any>(), repository.created)
    }

    @Test
    fun `a name under the server's minimum lands inline instead of as a 400`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.fillValidForm()
        vm.updateName("OS")
        vm.submit()
        advanceUntilIdle()
        assertEquals("Nama prestasi minimal 3 karakter", vm.uiState.value.formErrors.name)

        // Blank is a different message: nothing typed is missing, not too short.
        vm.updateName("   ")
        vm.submit()
        advanceUntilIdle()
        assertEquals("Nama prestasi wajib diisi", vm.uiState.value.formErrors.name)
    }

    @Test
    fun `a blank organizer and a blank rank are each named separately`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.fillValidForm()
        vm.updateOrganizer("")
        vm.updateRank("")
        vm.submit()
        advanceUntilIdle()

        assertEquals("Penyelenggara wajib diisi", vm.uiState.value.formErrors.organizer)
        assertEquals(
            "Peringkat wajib diisi (isi 0 bila tanpa peringkat)",
            vm.uiState.value.formErrors.rank
        )
    }

    /** A date nobody picked is missing, not out of range — the window has nothing to bind yet. */
    @Test
    fun `filing with no date at all reads as a missing field`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateParticipantType(ParticipantType.INDIVIDUAL)
        vm.updateType(AchievementType.SAINS)
        vm.updateLevel(AchievementLevel.PROVINSI)
        vm.updateName("Juara 1 OSN Provinsi")
        vm.updateOrganizer("Dinas Pendidikan Provinsi")
        vm.updateRank("1")
        vm.submit()
        advanceUntilIdle()

        assertEquals("Tanggal wajib diisi", vm.uiState.value.formErrors.date)
        assertEquals(emptyList<Any>(), repository.created)
    }

    // ---- how many people a submission claims (E-120008) ----

    /**
     * Core counts members per participant type: SCHOOL exactly none, INDIVIDUAL exactly one, GROUP
     * two or more. Anything else is `E-120008`, and the count is assembled here rather than by the
     * picker — self is never in the picker and always in the request.
     */
    @Test
    fun `an individual submission claims exactly its own submitter`() = runTest {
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

        vm.updateParticipantType(ParticipantType.INDIVIDUAL)
        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf(SELF_ID), repository.updated.single().memberIds)
    }

    @Test
    fun `a school award claims nobody`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        grant("verify:achievement")
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.updateParticipantType(ParticipantType.SCHOOL)
        vm.submit()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), repository.updated.single().memberIds)
    }

    @Test
    fun `a team submission claims its submitter plus the teammates, each once`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.updateParticipantType(ParticipantType.TEAM)
        // The picker leaves self out, but a list that reached the form some other way must not
        // claim the same person twice — the server counts these and answers a mismatch, not a
        // duplicate, with E-120008.
        vm.updateMembers(listOf("user-2", SELF_ID, "user-2"))
        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf(SELF_ID, "user-2"), repository.updated.single().memberIds)
    }

    @Test
    fun `leaving a team submission drops the teammates already picked`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateParticipantType(ParticipantType.TEAM)
        vm.updateMembers(listOf("user-2", "user-3"))
        assertEquals(listOf("user-2", "user-3"), vm.uiState.value.formState.members)

        vm.updateParticipantType(ParticipantType.INDIVIDUAL)

        assertEquals(emptyList<String>(), vm.uiState.value.formState.members)
    }

    // ---- the rank field ----

    /** A number keyboard still offers "-" and "." on some OEM builds, and Core takes neither. */
    @Test
    fun `the rank field keeps digits and drops everything else`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateRank("1a2")
        assertEquals("12", vm.uiState.value.formState.rank)

        vm.updateRank("-1")
        assertEquals("1", vm.uiState.value.formState.rank)

        vm.updateRank("1.5")
        assertEquals("15", vm.uiState.value.formState.rank)
    }

    @Test
    fun `a rank past the server's maximum is called out while it is being typed`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateRank("100")

        assertEquals("100", vm.uiState.value.formState.rank)
        assertNotNull(vm.uiState.value.formErrors.rank)

        vm.updateRank("10")

        assertNull(vm.uiState.value.formErrors.rank)
    }

    /** Typing has to be allowed to pass through empty on the way to a value. */
    @Test
    fun `an empty rank is not flagged until the form is submitted`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateRank("")

        assertNull(vm.uiState.value.formErrors.rank)
    }

    @Test
    fun `the no-placement shortcut writes the zero the server expects`() = runTest {
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        vm.updateNoRank(true)
        assertEquals("0", vm.uiState.value.formState.rank)
        assertNull(vm.uiState.value.formErrors.rank)

        // Unticking hands the field back empty rather than leaving the 0 behind as a real placement.
        vm.updateNoRank(false)
        assertEquals("", vm.uiState.value.formState.rank)
    }

    // ---- the team picker ----

    @Test
    fun `the picker never offers the submitter themselves`() = runTest {
        repository.candidatesResult = Resource.Success(
            listOf(
                TeamMemberCandidate(id = SELF_ID, name = "Fauzan"),
                TeamMemberCandidate(id = "user-2", name = "Rani")
            )
        )
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        assertEquals(listOf("user-2"), vm.uiState.value.memberCandidates.map { it.value })
        assertEquals(listOf("Rani"), vm.uiState.value.memberCandidates.map { it.label })
        assertFalse(vm.uiState.value.isLoadingMemberCandidates)
    }

    @Test
    fun `a picker that could not be loaded stops spinning`() = runTest {
        repository.candidatesResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        vm.start()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoadingMemberCandidates)
        assertEquals(emptyList<Any>(), vm.uiState.value.memberCandidates)
    }

    // ---- uploads that fail before any byte leaves ----

    /**
     * A picked file reaches the form only once it is uploaded. Its name showing earlier would be a
     * photo that is attached to nothing, and the submit that follows would be refused for a photo
     * the reader can see on screen.
     */
    @Test
    fun `an upload that could not even be prepared leaves nothing staged`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns
            Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickPhoto(PickedFile.Read("foto.jpg", "image/jpeg", ByteArray(8)))
        advanceUntilIdle()

        assertEquals("", vm.uiState.value.formState.photoFileName)
        assertNull(vm.uiState.value.formState.photoKey)
        assertFalse(vm.uiState.value.isUploadingPhoto)
        assertEquals(
            listOf(AchievementCreateEffect.ShowToast("Masalah koneksi internet", true)),
            effects
        )
    }

    @Test
    fun `a presigned response with no upload url is a failure, not a silent no-op`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns Resource.Success(
            Presigned(success = true, uploadUrl = null, key = "uploads/sertifikat.pdf")
        )
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("sertifikat.pdf", "application/pdf", ByteArray(8)))
        advanceUntilIdle()

        assertEquals("", vm.uiState.value.formState.attachmentFileName)
        assertNull(vm.uiState.value.formState.attachmentKey)
        assertFalse(vm.uiState.value.isUploadingAttachment)
        assertEquals(
            listOf(AchievementCreateEffect.ShowToast("Gagal mendapatkan URL unggah", true)),
            effects
        )
    }

    // ---- a replacement that fails leaves the file it would have replaced ----

    /**
     * Ganti Berkas with an upload that fails, then Simpan Perubahan. An emptied key would go out as
     * the explicit null, which deletes a verifier's certificate and refuses a submitter's save.
     */
    private suspend fun TestScope.assertStoredCertificateStays(answer: Resource<Presigned>, refusal: String) {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns answer
        repository.detail = Resource.Success(storedAchievement())
        mapOf("submitter" to emptyArray(), "verifier" to arrayOf("verify:achievement")).forEach { (role, permissions) ->
            grant(*permissions)
            val vm = viewModel(storage())
            val effects = recordEffects(vm.effect)
            vm.start("ach-1")
            advanceUntilIdle()

            vm.pickAttachment(PickedFile.Read("baru.pdf", "application/pdf", ByteArray(8)))
            awaitUpload(vm)

            val form = vm.uiState.value.formState
            assertEquals(role, "sertifikat.pdf", form.attachmentFileName)
            assertEquals(role, "uploads/sertifikat.pdf", form.attachmentKey)
            assertEquals(role, "https://cdn.test/sertifikat.pdf", form.attachmentUrl)
            assertEquals(role, listOf(AchievementCreateEffect.ShowToast(refusal, true)), effects)

            vm.submit()
            advanceUntilIdle()

            assertEquals(role, UpdateAchievement.AttachmentEdit.Unchanged, repository.updated.last().attachmentKey)
        }
        assertEquals(2, repository.updated.size)
    }

    @Test
    fun `a certificate stays when its replacement could not be prepared`() = runTest {
        assertStoredCertificateStays(Resource.Error("Masalah koneksi internet"), "Masalah koneksi internet")
    }

    @Test
    fun `a certificate stays when its replacement got no upload url`() = runTest {
        assertStoredCertificateStays(
            Resource.Success(presigned("baru.pdf").copy(uploadUrl = null)),
            "Gagal mendapatkan URL unggah"
        )
    }

    @Test
    fun `a certificate stays when its replacement got no key to save`() = runTest {
        assertStoredCertificateStays(
            Resource.Success(presigned("baru.pdf").copy(key = null)),
            "Gagal mendapatkan URL unggah"
        )
    }

    @Test
    fun `a certificate stays when storage refuses its replacement`() = runTest {
        assertStoredCertificateStays(
            Resource.Success(presigned("baru.pdf").copy(uploadUrl = REFUSED_UPLOAD_URL)),
            "Gagal mengunggah berkas ke server"
        )
    }

    @Test
    fun `a replaced certificate is saved under its new key`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns Resource.Success(presigned("baru.pdf"))
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel(storage())
        vm.start("ach-1")
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("baru.pdf", "application/pdf", ByteArray(8)))
        awaitUpload(vm)
        vm.submit()
        advanceUntilIdle()

        val form = vm.uiState.value.formState
        assertEquals("baru.pdf", form.attachmentFileName)
        assertEquals("https://preview.test/baru.pdf", form.attachmentUrl)
        assertEquals(
            UpdateAchievement.AttachmentEdit.Set("uploads/baru.pdf"),
            repository.updated.single().attachmentKey
        )
    }

    @Test
    fun `a second replacement that fails keeps the first one`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returnsMany listOf(
            Resource.Success(presigned("baru.pdf")),
            Resource.Error("Masalah koneksi internet")
        )
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel(storage())
        vm.start("ach-1")
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("baru.pdf", "application/pdf", ByteArray(8)))
        awaitUpload(vm)
        vm.pickAttachment(PickedFile.Read("kedua.pdf", "application/pdf", ByteArray(8)))
        awaitUpload(vm)

        val form = vm.uiState.value.formState
        assertEquals("baru.pdf", form.attachmentFileName)
        assertEquals("uploads/baru.pdf", form.attachmentKey)
        assertEquals("https://preview.test/baru.pdf", form.attachmentUrl)

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            UpdateAchievement.AttachmentEdit.Set("uploads/baru.pdf"),
            repository.updated.single().attachmentKey
        )
    }

    @Test
    fun `a photo stays when its replacement fails`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns
            Resource.Success(presigned("baru.jpg").copy(uploadUrl = REFUSED_UPLOAD_URL))
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel(storage())
        val effects = recordEffects(vm.effect)
        vm.start("ach-1")
        advanceUntilIdle()

        vm.pickPhoto(PickedFile.Read("baru.jpg", "image/jpeg", ByteArray(8)))
        awaitUpload(vm)

        val form = vm.uiState.value.formState
        assertEquals("foto.jpg", form.photoFileName)
        assertEquals("uploads/foto.jpg", form.photoKey)
        assertEquals("https://cdn.test/foto.jpg", form.photoUrl)
        assertEquals(
            listOf(AchievementCreateEffect.ShowToast("Gagal mengunggah berkas ke server", true)),
            effects
        )
    }

    private fun presigned(fileName: String) = Presigned(
        success = true,
        uploadUrl = "https://storage.test/$fileName",
        previewUrl = "https://preview.test/$fileName",
        key = "uploads/$fileName"
    )

    /** Takes every file except one sent to [REFUSED_UPLOAD_URL]. */
    private fun storage() = OkHttpClient.Builder().addInterceptor { chain ->
        val refused = chain.request().url.toString() == REFUSED_UPLOAD_URL
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(if (refused) 403 else 200)
            .message(if (refused) "Forbidden" else "OK")
            .body("".toResponseBody())
            .build()
    }.build()

    /** The upload runs on the real IO dispatcher, which advanceUntilIdle does not wait for. */
    private suspend fun TestScope.awaitUpload(vm: AchievementCreateViewModel) {
        vm.uiState.first { !it.isUploadingPhoto && !it.isUploadingAttachment }
        advanceUntilIdle()
    }

    // ---- start() and submit() are both re-entrant ----

    /**
     * The screen re-runs its `LaunchedEffect`. Refetching there would cost a round trip and, worse,
     * overwrite the form with the stored record — throwing away whatever had been typed into it.
     */
    @Test
    fun `a recomposition neither refetches the record nor discards what was typed`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.updateName("Juara 1 OSN Nasional")
        vm.start("ach-1")
        advanceUntilIdle()

        assertEquals(listOf("ach-1"), repository.detailCalls)
        assertEquals("Juara 1 OSN Nasional", vm.uiState.value.formState.name)
    }

    @Test
    fun `a double tap on save writes once`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val inFlight = CompletableDeferred<Unit>()
        repository.writeGate = inFlight
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSubmitting)

        vm.submit()
        advanceUntilIdle()

        inFlight.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.updated.size)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    /** Saving a form that is still being filled in from the record would write the empty one. */
    @Test
    fun `save does nothing while the record is still loading`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val stillReading = CompletableDeferred<Unit>()
        repository.detailGate = stillReading
        val vm = viewModel()
        vm.start("ach-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isLoadingRecord)

        vm.submit()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.updated)

        stillReading.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoadingRecord)
    }

    // ---- what a save says on its way out ----

    @Test
    fun `a saved edit says so and then leaves the form`() = runTest {
        repository.detail = Resource.Success(storedAchievement())
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            listOf(
                AchievementCreateEffect.ShowToast("Perubahan prestasi tersimpan"),
                AchievementCreateEffect.NavigateBack
            ),
            effects
        )
        assertFalse(vm.uiState.value.isSubmitting)
    }

    /**
     * The other half of the field-error mapping: a refusal that names no input of this form — a
     * `_root` error, or a key the form has no slot for — is left to the toast rather than dropped
     * onto whichever field happened to be nearest.
     */
    @Test
    fun `a refusal that names no input of this form is left to the toast`() = runTest {
        val refusal = "Jumlah peserta tidak sesuai dengan jenis prestasi (E-120008)"
        repository.detail = Resource.Success(storedAchievement())
        repository.updateResult = Resource.Error(
            message = refusal,
            fieldErrors = listOf(
                FieldError("_root", refusal),
                FieldError("cabang", "Bidang lomba tidak dikenali")
            )
        )
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start("ach-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(AchievementFormErrors(), vm.uiState.value.formErrors)
        assertEquals(refusal, vm.uiState.value.error)
        assertEquals(listOf(AchievementCreateEffect.ShowToast(refusal, true)), effects)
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

    @Test
    fun `a photo that could not be read says so instead of crashing`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickPhoto(PickedFile.Unreadable("foto.jpg", "image/jpeg"))
        advanceUntilIdle()

        assertEquals(
            listOf(AchievementCreateEffect.ShowToast("Foto tidak bisa dibaca. Pastikan foto tersedia di perangkat, lalu coba lagi.", true)),
            effects
        )
        assertFalse(vm.uiState.value.isUploadingPhoto)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a photo the reader stopped at the limit is refused on its size`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickPhoto(PickedFile.TooLarge("foto.jpg", "image/jpeg"))
        advanceUntilIdle()

        assertEquals(listOf(AchievementCreateEffect.ShowToast("Ukuran foto terlalu besar. Maksimal 5MB.", true)), effects)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a photo in an unsupported format is refused on its format`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickPhoto(PickedFile.Read("sertifikat.pdf", "application/pdf", ByteArray(8)))
        advanceUntilIdle()

        assertEquals(listOf(AchievementCreateEffect.ShowToast("Format foto tidak didukung (PNG/JPG).", true)), effects)
    }

    @Test
    fun `an attachment that could not be read says so instead of crashing`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Unreadable("sertifikat.pdf", "application/pdf"))
        advanceUntilIdle()

        assertEquals(
            listOf(AchievementCreateEffect.ShowToast("File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi.", true)),
            effects
        )
        assertFalse(vm.uiState.value.isUploadingAttachment)
    }

    @Test
    fun `an attachment over the limit is refused before anything is uploaded`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        vm.start()
        advanceUntilIdle()

        vm.pickAttachment(
            PickedFile.Read("sertifikat.pdf", "application/pdf", ByteArray(MAX_ACHIEVEMENT_FILE_BYTES.toInt() + 1))
        )
        advanceUntilIdle()

        assertEquals(listOf(AchievementCreateEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5MB.", true)), effects)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    private companion object {
        const val REFUSED_UPLOAD_URL = "https://storage.test/refused"
    }
}
