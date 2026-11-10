package com.android.feature.letter.ui.revise

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.UserInfo
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.letterAttachment
import com.android.feature.letter.letterDetail
import com.android.feature.letter.listRecipients
import com.android.feature.letter.picked
import com.android.feature.letter.record
import com.android.feature.letter.silenceAndroidLog
import com.android.feature.letter.successWithNoData
import com.android.feature.letter.ui.create.LetterApplicant
import com.android.feature.letter.ui.create.MAX_LETTER_ATTACHMENTS
import com.android.feature.letter.ui.create.MAX_LETTER_ATTACHMENT_BYTES
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Perbaiki Surat — reopening a letter the reviewer sent back, and resubmitting it.
 *
 * Almost all of this is prefill. `loadLetter` has to take the ISO strings the server stored and put
 * them back into the pickers the applicant originally used, which means splitting them into a date
 * and a clock, deriving a file name from a storage key, and — deliberately — locking the type
 * dropdown to the single type the letter already is.
 *
 * The submit half is still the permissive twin of create over attachments — none is required, so
 * `formErrors.attachment` is permanently null here. The form asks for no minimum number of names:
 * the applicant is one of them and arrives inside `recipients`, so prefill has to lift them back
 * out — by id, never by position — or they would be listed twice.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterReviseViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val uploadRepository: UploadRepository = mockk()
    private val okHttpClient: OkHttpClient = mockk()
    private val call: Call = mockk()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(dispatcher)
        coEvery { uploadRepository.createPresignedUrl(any()) } answers {
            val request = firstArg<CreatePresigned>()
            Resource.Success(
                Presigned(
                    success = true,
                    uploadUrl = "https://storage.test/upload/${request.fileName}",
                    key = "letters/staged/${request.fileName}",
                )
            )
        }
        every { okHttpClient.newCall(any()) } returns call
        every { call.execute() } answers { uploadAccepted() }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LetterReviseViewModel(
        getLetterDetailUseCase = GetLetterDetailUseCase(repository),
        updateLetterUseCase = UpdateLetterUseCase(repository),
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
        getListrecipientsUseCase = GetListrecipientsUseCase(repository),
        uploadOkHttpClient = okHttpClient,
    )

    private fun uploadAccepted(): Response = Response.Builder()
        .request(Request.Builder().url("https://storage.test/upload/surat.pdf").build())
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body("".toResponseBody(null))
        .build()

    /**
     * Drains the scheduler until [predicate] holds — `uploadFileToUrl` wraps its PUT in
     * `withContext(Dispatchers.IO)`, so `advanceUntilIdle()` alone returns while the (mocked,
     * instant) call is still resuming on a real thread. Bounded, so a hang fails rather than spins.
     */
    private fun TestScope.drainUntil(predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            advanceUntilIdle()
            if (predicate()) return
            Thread.sleep(2)
        }
        advanceUntilIdle()
        assertTrue("timed out waiting for the upload to land", predicate())
    }

    private fun TestScope.attach(
        vm: LetterReviseViewModel,
        fileName: String = "perbaikan.pdf",
        mimeType: String = "application/pdf",
    ) {
        val before = vm.uiState.value.formState.attachments.size
        vm.pickAttachment(PickedFile.Read(fileName, mimeType, ByteArray(16)))
        drainUntil { vm.uiState.value.formState.attachments.size > before }
    }

    // ---- prefill ----

    @Test
    fun `an ISO period is split back into the pickers it came from`() = runTest {
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        val form = vm.uiState.value.formState
        // The `Z` is dropped rather than converted — the wall clock the applicant typed is the
        // wall clock they get back, whatever zone the phone is in.
        assertEquals("2026-08-28", form.startDate)
        assertEquals("07:00", form.startTime)
        assertEquals("2026-08-29", form.endDate)
        assertEquals("15:30", form.endTime)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `the rest of the form is prefilled too`() = runTest {
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        val form = vm.uiState.value.formState
        assertEquals(LetterType.DISPENSATION, form.letterType)
        assertEquals("Permohonan Dispensasi", form.title)
        assertEquals("Mengikuti lomba olimpiade sains tingkat provinsi", form.description)
        assertEquals(listOf("user-2"), form.ccList.map { it.value })
        assertTrue(form.isPrinted)
    }

    @Test
    fun `the applicant is lifted out of the letter's names and locked in front of them`() = runTest {
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(
                    recipients = listOf(
                        UserInfo(id = "user-1", name = "Fauzan"),
                        UserInfo(id = "user-2", name = "Budi Santoso"),
                    )
                )
            )
        }
        repository.recipientsAnswer = {
            Resource.Success(listOf(listRecipients(id = "user-1", name = "Fauzan"), listRecipients(id = "user-2")))
        }
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(LetterApplicant("user-1", "Fauzan"), state.applicant)
        // Left in `ccList` they would be shown, counted and submitted twice.
        assertEquals(listOf("user-2"), state.formState.ccList.map { it.value })
        assertEquals(listOf("user-2"), state.studentOptions.map { it.value })
    }

    @Test
    fun `no names are asked for until the letter says which type it is`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        // Dispensasi lists students only (SG-221), so a read before the type is known would be
        // the wrong list, and the applicant to leave out is not known yet either.
        assertTrue(repository.recipientQueries.isEmpty())

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertEquals(listOf<Pair<String?, LetterType?>>("" to LetterType.DISPENSATION), repository.recipientQueries)
    }

    @Test
    fun `a prefilled name keeps its label though no search returns it`() = runTest {
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(recipients = listOf(UserInfo(id = "user-9", name = "Rahmat Hidayat")))
            )
        }
        // The first page of candidates does not hold them: the school has more users than a page.
        repository.recipientsAnswer = { Resource.Success(listOf(listRecipients(id = "user-2"))) }
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertEquals(listOf(picked("user-9", "Rahmat Hidayat")), vm.uiState.value.formState.ccList)
    }

    @Test
    fun `typing searches the server once the typing stops`() = runTest {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.searchRecipients("Ra")
        advanceTimeBy(100)
        vm.searchRecipients("Rahmat")
        advanceUntilIdle()

        assertEquals(
            listOf<Pair<String?, LetterType?>>("" to LetterType.DISPENSATION, "Rahmat" to LetterType.DISPENSATION),
            repository.recipientQueries
        )
    }

    @Test
    fun `an attachment's file name is derived from the tail of its storage key`() = runTest {
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(
                    attachments = listOf(
                        letterAttachment(key = "letters/staged/2026/surat-izin.pdf"),
                        letterAttachment(type = "PHOTO", key = "bukti.jpg"),
                    )
                )
            )
        }
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        val attachments = vm.uiState.value.formState.attachments
        // `substringAfterLast('/')` — a key with no slash at all is its own file name.
        assertEquals(listOf("surat-izin.pdf", "bukti.jpg"), attachments.map { it.fileName })
        assertEquals(listOf("letters/staged/2026/surat-izin.pdf", "bukti.jpg"), attachments.map { it.key })
        assertEquals(listOf("DOCUMENT", "PHOTO"), attachments.map { it.type })
    }

    @Test
    fun `an unparseable date leaves both pickers empty rather than guessing`() = runTest {
        repository.detailAnswer = {
            Resource.Success(letterDetail(beginDate = "27 Agustus 2026", endDate = null))
        }
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        val form = vm.uiState.value.formState
        assertEquals("", form.startDate)
        assertEquals("", form.startTime)
        assertEquals("", form.endDate)
        assertEquals("", form.endTime)
    }

    @Test
    fun `a date with no offset is accepted just the same`() = runTest {
        repository.detailAnswer = {
            Resource.Success(letterDetail(beginDate = "2026-08-28T07:00:00", endDate = "2026-08-29T15:30:00"))
        }
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertEquals("2026-08-28", vm.uiState.value.formState.startDate)
        assertEquals("07:00", vm.uiState.value.formState.startTime)
    }

    @Test
    fun `the type dropdown is locked to the letter's own type`() = runTest {
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        // Revise resubmits the same letter; changing its type would be a different request
        // altogether, so the dropdown is left with nothing else to choose.
        val options = vm.uiState.value.letterTypeOptions
        assertEquals(1, options.size)
        assertEquals(LetterType.DISPENSATION, options.single().value)
        assertEquals("Surat Dispensasi", options.single().label)
    }

    @Test
    fun `a 2xx with no letter in it says the letter was not found`() = runTest {
        repository.detailAnswer = { successWithNoData() }
        val vm = viewModel()

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertEquals("Data surat tidak ditemukan", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a failed load surfaces the server's message on screen and as a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Surat tidak ditemukan (E-100005)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertEquals("Surat tidak ditemukan (E-100005)", vm.uiState.value.error)
        assertTrue(
            effects.contains(LetterReviseEffect.ShowToast("Surat tidak ditemukan (E-100005)", true))
        )
    }

    // ---- editing ----

    @Test
    fun `a short title complains only once something has been typed`() = runTest {
        val vm = viewModel()

        vm.updateTitle("")
        assertNull(vm.uiState.value.formErrors.title)
        vm.updateTitle("ab")
        assertEquals("Minimal 3 karakter", vm.uiState.value.formErrors.title)
        vm.updateTitle("abc")
        assertNull(vm.uiState.value.formErrors.title)
    }

    @Test
    fun `the time pickers do not cross-check here, unlike create's`() = runTest {
        val vm = viewModel()

        vm.selectStartTime("09:00")
        vm.selectEndTime("08:00")

        // `LetterCreateViewModel.selectEndTime` would have raised "Waktu kembali tidak boleh
        // kurang dari waktu mulai" on the spot. Revise only finds out at submit.
        assertNull(vm.uiState.value.formErrors.endTime)
        assertFalse(vm.uiState.value.isEndTimePickerVisible)
    }

    @Test
    fun `an inverted time range is caught at submit instead`() = runTest {
        repository.detailAnswer = { Resource.Success(letterDetail(letterType = "EXIT_PERMIT")) }
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.selectStartTime("09:00")
        vm.selectEndTime("08:00")
        vm.submit()
        advanceUntilIdle()

        assertEquals(
            "Waktu kembali tidak boleh kurang dari waktu mulai",
            vm.uiState.value.formErrors.endTime
        )
        assertTrue(repository.updated.isEmpty())
    }

    @Test
    fun `the date pickers do cross-check`() = runTest {
        val vm = viewModel()

        vm.selectStartDate("2026-08-27")
        vm.selectEndDate("2026-08-26")

        assertEquals(
            "Tanggal selesai tidak boleh kurang dari tanggal mulai",
            vm.uiState.value.formErrors.endDate
        )
    }

    // ---- submitting ----

    @Test
    fun `submitting without loading a letter first refuses and reaches nothing`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf(LetterReviseEffect.ShowToast("ID Surat tidak valid", true)), effects)
        assertTrue(repository.updated.isEmpty())
        assertFalse("the button must not be left disabled", vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a resubmitted letter carries the RESUBMIT action and its round-tripped dates`() = runTest {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        val (id, sent) = repository.updated.single()
        assertEquals("letter-1", id)
        assertEquals("RESUBMIT", sent.actions)
        // Split apart on load and stitched back together on submit — byte for byte what came in.
        assertEquals("2026-08-28T07:00:00.000Z", sent.beginDate)
        assertEquals("2026-08-29T15:30:00.000Z", sent.endDate)
        assertEquals("DISPENSATION", sent.letterType)
        // The applicant heads the list, the letter's other names follow.
        assertEquals(listOf("user-1", "user-2"), sent.recipientIds)
        assertEquals(listOf("letters/staged/2026/surat-izin.pdf"), sent.attachments.map { it.key })
    }

    @Test
    fun `the button is disabled on the first tap, before the coroutine starts`() = runTest {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()

        // Set synchronously rather than inside `launch`, so a double tap has no gap to slip into.
        assertTrue(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a double tap sends one resubmit, not two`() = runTest {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.updated.size)
    }

    @Test
    fun `success waits a second before leaving the screen`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()
        advanceTimeBy(500)
        runCurrent()

        // The toast has to be readable before the screen goes.
        assertEquals(listOf(LetterReviseEffect.ShowToast("Perbaikan surat berhasil dikirim")), effects)
        assertTrue(vm.uiState.value.submitSuccess)

        advanceUntilIdle()

        assertEquals(
            listOf(
                LetterReviseEffect.ShowToast("Perbaikan surat berhasil dikirim"),
                LetterReviseEffect.NavigateBack,
            ),
            effects
        )
    }

    @Test
    fun `a refused resubmit keeps the reader on the form`() = runTest {
        repository.updateAnswer = { Resource.Error("Surat sudah tidak dalam status revisi (E-140007)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals("Surat sudah tidak dalam status revisi (E-140007)", vm.uiState.value.error)
        assertFalse(vm.uiState.value.submitSuccess)
        assertFalse(vm.uiState.value.isSubmitting)
        assertTrue(
            effects.contains(
                LetterReviseEffect.ShowToast("Surat sudah tidak dalam status revisi (E-140007)", true)
            )
        )
    }

    // ---- the permissive half of the contract ----

    @Test
    fun `no attachment is required to resubmit a Surat Tugas`() = runTest {
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(
                    letterType = "DUTY_ASSIGNMENT",
                    attachments = emptyList(),
                )
            )
        }
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.updated.size)
        // An empty attachment list is exactly what makes the mapper send `attachments = null`, so
        // the server leaves the letter's existing files where they are.
        assertTrue(repository.updated.single().second.attachments.isEmpty())
        assertNull(
            "revise never fills this field in",
            vm.uiState.value.formErrors.attachment
        )
    }

    @Test
    fun `a refusal naming recipientIds lands on the names field and any edit clears it`() = runTest {
        repository.updateAnswer = {
            Resource.Error(
                message = "Nama tidak valid",
                fieldErrors = listOf(FieldError("recipientIds", "Nama tidak valid")),
            )
        }
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals("Nama tidak valid", vm.uiState.value.formErrors.cc)

        vm.updateCcList(listOf(picked("user-7")))

        assertNull(vm.uiState.value.formErrors.cc)
    }

    @Test
    fun `every letter type resubmits with the applicant as the only name`() = runTest {
        LetterType.entries.forEach { type ->
            val repository = FakeLetterRepository()
            repository.detailAnswer = {
                Resource.Success(letterDetail(letterType = type.name, recipients = emptyList()))
            }
            val vm = LetterReviseViewModel(
                getLetterDetailUseCase = GetLetterDetailUseCase(repository),
                updateLetterUseCase = UpdateLetterUseCase(repository),
                createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
                getListrecipientsUseCase = GetListrecipientsUseCase(repository),
                uploadOkHttpClient = okHttpClient,
            )
            vm.loadLetter("letter-1")
            advanceUntilIdle()

            vm.submit()
            advanceUntilIdle()

            assertEquals(type.name, 1, repository.updated.size)
            assertEquals(
                type.name,
                listOf("user-1"),
                repository.updated.single().second.recipientIds
            )
        }
    }

    @Test
    fun `a recipient chosen by hand replaces the prefilled one`() = runTest {
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(recipients = listOf(UserInfo(id = "user-2"), UserInfo(id = null)))
            )
        }
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        // A recipient record with no id is dropped on the way in rather than sent back as null.
        assertEquals(listOf("user-2"), vm.uiState.value.formState.ccList.map { it.value })

        vm.updateCcList(listOf(picked("user-7"), picked("user-8")))
        vm.submit()
        advanceUntilIdle()

        // The applicant is not one of the names the picker may replace.
        assertEquals(
            listOf("user-1", "user-7", "user-8"),
            repository.updated.single().second.recipientIds
        )
    }

    @Test
    fun `the print toggle is kept on the form even though the request cannot carry it`() = runTest {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        vm.updateIsPrinted(false)
        vm.submit()
        advanceUntilIdle()

        // `LetterActions.isPrinted` is set from the form and then dropped by the mapper, because
        // `LetterActionRequest` has no field for it. See LetterMapperTest.
        assertFalse(vm.uiState.value.formState.isPrinted)
        assertFalse(repository.updated.single().second.isPrinted)
    }

    // ---- attachments on the revise form ----

    @Test
    fun `a replacement file is staged under the key the server handed back`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        attach(vm, fileName = "perbaikan.pdf", mimeType = "application/pdf")

        val attachment = vm.uiState.value.formState.attachments.single()
        assertEquals("perbaikan.pdf", attachment.fileName)
        assertEquals("letters/staged/perbaikan.pdf", attachment.key)
        assertEquals("DOCUMENT", attachment.type)
        assertFalse(vm.uiState.value.isUploadingAttachment)
        assertTrue(effects.contains(LetterReviseEffect.ShowToast("Berhasil mengupload lampiran")))
    }

    @Test
    fun `an image is staged as a PHOTO here too`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        attach(vm, fileName = "bukti.jpg", mimeType = "image/jpeg")

        assertEquals("PHOTO", vm.uiState.value.formState.attachments.single().type)
    }

    @Test
    fun `the prefilled attachments count against the same cap`() = runTest {
        // Two came back with the letter, so only one more fits before the next is refused.
        repository.detailAnswer = {
            Resource.Success(
                letterDetail(
                    attachments = listOf(
                        letterAttachment(key = "letters/a.pdf"),
                        letterAttachment(key = "letters/b.pdf"),
                    )
                )
            )
        }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        attach(vm, fileName = "c.pdf")
        vm.pickAttachment(PickedFile.Read("d.pdf", "application/pdf", ByteArray(16)))
        drainUntil { effects.contains(LetterReviseEffect.ShowToast("Maksimal 3 lampiran", true)) }

        assertEquals(MAX_LETTER_ATTACHMENTS, vm.uiState.value.formState.attachments.size)
        // The cap is checked first, so the refused file never costs a presigned-URL round trip.
        coVerify(exactly = 1) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a failed presign clears the spinner and says why`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns
            Resource.Error("Ukuran berkas melebihi batas")
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("perbaikan.pdf", "application/pdf", ByteArray(16)))
        drainUntil { !vm.uiState.value.isUploadingAttachment && effects.isNotEmpty() }

        assertTrue(vm.uiState.value.formState.attachments.isEmpty())
        assertTrue(effects.contains(LetterReviseEffect.ShowToast("Ukuran berkas melebihi batas", true)))
    }

    @Test
    fun `a rejected PUT is reported rather than staged`() = runTest {
        every { call.execute() } answers {
            Response.Builder()
                .request(Request.Builder().url("https://storage.test/upload/perbaikan.pdf").build())
                .protocol(Protocol.HTTP_1_1)
                .code(403)
                .message("Forbidden")
                .body("".toResponseBody(null))
                .build()
        }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("perbaikan.pdf", "application/pdf", ByteArray(16)))
        drainUntil { !vm.uiState.value.isUploadingAttachment && effects.isNotEmpty() }

        // The presigned URL was handed out but the bucket refused the body — the form must not
        // pretend the file is there.
        assertTrue(vm.uiState.value.formState.attachments.isEmpty())
        assertTrue(effects.contains(LetterReviseEffect.ShowToast("Gagal mengupload file ke server", true)))
    }

    @Test
    fun `removing an attachment removes it by position`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        attach(vm, fileName = "satu.pdf")
        attach(vm, fileName = "dua.pdf")

        vm.removeAttachment(0)

        assertEquals(listOf("dua.pdf"), vm.uiState.value.formState.attachments.map { it.fileName })
    }

    @Test
    fun `a newly uploaded file is resubmitted alongside the ones already on the letter`() = runTest {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()
        attach(vm, fileName = "perbaikan.pdf")

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            listOf("letters/staged/2026/surat-izin.pdf", "letters/staged/perbaikan.pdf"),
            repository.updated.single().second.attachments.map { it.key }
        )
    }

    // ---- the odds and ends the screen still needs ----

    @Test
    fun `a failed recipient read says so instead of leaving an empty dropdown unexplained`() = runTest {
        repository.recipientsAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.studentOptions.isEmpty())
        assertTrue(effects.contains(LetterReviseEffect.ShowToast("Masalah koneksi internet", true)))
    }

    @Test
    fun `a recipient with no id or no name is dropped rather than shown blank`() = runTest {
        repository.recipientsAnswer = {
            Resource.Success(listOf(listRecipients(id = null), listRecipients(id = "user-5", name = "Dewi")))
        }
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()

        assertEquals(listOf("user-5"), vm.uiState.value.studentOptions.map { it.value })
    }

    @Test
    fun `dismissing a picker leaves the field untouched`() = runTest {
        val vm = viewModel()

        vm.showStartDatePicker()
        vm.showEndDatePicker()
        vm.dismissDatePicker()
        vm.showStartTimePicker()
        vm.showEndTimePicker()
        vm.dismissTimePicker()

        assertFalse(vm.uiState.value.isStartDatePickerVisible)
        assertFalse(vm.uiState.value.isEndDatePickerVisible)
        assertFalse(vm.uiState.value.isStartTimePickerVisible)
        assertFalse(vm.uiState.value.isEndTimePickerVisible)
    }

    @Test
    fun `the description is counted in words here too`() = runTest {
        val vm = viewModel()

        vm.updateDescription(List(101) { "kata" }.joinToString(" "))
        assertEquals("Maksimal 100 kata", vm.uiState.value.formErrors.description)

        vm.updateDescription(List(100) { "kata" }.joinToString(" "))
        assertNull(vm.uiState.value.formErrors.description)
    }

    @Test
    fun `clearError clears only the banner, and navigateBack still works`() = runTest {
        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        vm.loadLetter("letter-1")
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        vm.clearError()
        vm.showValidationError("Lengkapi dulu formulirnya")
        vm.navigateBack()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertTrue(effects.contains(LetterReviseEffect.ShowToast("Lengkapi dulu formulirnya", true)))
        assertTrue(effects.contains(LetterReviseEffect.NavigateBack))
    }

    @Test
    fun `a file that could not be read says so instead of crashing`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Unreadable("surat.pdf", "application/pdf"))
        advanceUntilIdle()

        assertEquals(
            listOf(LetterReviseEffect.ShowToast("File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi.", true)),
            effects
        )
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a file the reader stopped at the limit is refused on its size`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.TooLarge("surat.pdf", "application/pdf"))
        advanceUntilIdle()

        assertEquals(listOf(LetterReviseEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5MB.", true)), effects)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a file over the limit is refused before anything is uploaded`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("surat.pdf", "application/pdf", ByteArray(MAX_LETTER_ATTACHMENT_BYTES.toInt() + 1)))
        advanceUntilIdle()

        assertEquals(listOf(LetterReviseEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5MB.", true)), effects)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a file in an unsupported format is refused on its format`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.TooLarge("surat.docx", "application/msword"))
        advanceUntilIdle()

        assertEquals(listOf(LetterReviseEffect.ShowToast("Format file tidak didukung.", true)), effects)
    }
}
