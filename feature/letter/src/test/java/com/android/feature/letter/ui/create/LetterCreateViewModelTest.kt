package com.android.feature.letter.ui.create

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.FakeUserRepository
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.usecase.CreateLetterUseCase
import com.android.feature.letter.domain.usecase.GetAvailableLetterTypesUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.letter
import com.android.feature.letter.listRecipients
import com.android.feature.letter.picked
import com.android.feature.letter.record
import com.android.feature.letter.silenceAndroidLog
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
 * Raising a letter: what the form refuses, and what it finally sends.
 *
 * Create demands an attachment for *every* letter type, asserted per type below, because "for
 * every type" is exactly the kind of rule a later `when` branch quietly narrows. The names need no
 * minimum: the applicant is one of the names the letter carries (CR-741), so every type is filed
 * with a list that holds nobody else.
 *
 * The date/time fields are the other half. `formatToIsoDate` stamps a `Z` onto whatever wall clock
 * the pickers collected, with no zone conversion at all — the same convention the detail screen
 * reads by, and the opposite of `DateUtils`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterCreateViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val userRepository = FakeUserRepository()
    private val uploadRepository: UploadRepository = mockk()
    private val okHttpClient: OkHttpClient = mockk()
    private val call: Call = mockk()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(dispatcher)
        repository.recipientsAnswer = {
            Resource.Success(listOf(listRecipients(id = "user-2"), listRecipients(id = "user-3", name = "Citra")))
        }
        // A presigned URL whose staged key echoes the file name, so an assertion can tell which
        // upload produced which attachment.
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

    private fun viewModel() = LetterCreateViewModel(
        createLetterUseCase = CreateLetterUseCase(repository),
        getUserLettersUseCase = GetUserLettersUseCase(repository),
        getAvailableLetterTypesUseCase = GetAvailableLetterTypesUseCase(),
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
        getListrecipientsUseCase = GetListrecipientsUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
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
     * Drains the scheduler until [predicate] holds.
     *
     * The upload hop is the one thing here that leaves the test dispatcher — `uploadFileToUrl`
     * wraps its PUT in `withContext(Dispatchers.IO)`, so `advanceUntilIdle()` on its own returns
     * while the (mocked, instant) call is still resuming on a real thread. Bounded, so a genuine
     * hang fails the test instead of spinning forever.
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
        vm: LetterCreateViewModel,
        fileName: String = "surat.pdf",
        mimeType: String = "application/pdf",
    ) {
        val before = vm.uiState.value.formState.attachments.size
        vm.pickAttachment(PickedFile.Read(fileName, mimeType, ByteArray(16)))
        drainUntil { vm.uiState.value.formState.attachments.size > before }
    }

    /** Filled in far enough that only the field under test can still fail validation. */
    private fun LetterCreateViewModel.fillValidDispensation() {
        updateLetterType(LetterType.DISPENSATION)
        updateTitle("Permohonan Dispensasi")
        updateDescription("Mengikuti lomba olimpiade sains tingkat provinsi")
        selectStartDate("2026-08-27")
        selectEndDate("2026-08-28")
        updateCcList(listOf(picked("user-2")))
    }

    // ---- the options the form opens with ----

    @Test
    fun `the type dropdown offers the five letter types still issued, labelled`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(
            listOf(
                "Surat Tugas",
                "Surat Dispensasi",
                "Surat Keterangan Aktif",
                "Surat Rekomendasi",
                "Kustomisasi Surat"
            ),
            vm.uiState.value.letterTypeOptions.map { it.label }
        )
        assertEquals(
            listOf(
                LetterType.DUTY_ASSIGNMENT,
                LetterType.DISPENSATION,
                LetterType.ACTIVE_STUDENT,
                LetterType.RECOMMENDATION,
                LetterType.CUSTOM
            ),
            vm.uiState.value.letterTypeOptions.map { it.value }
        )
    }

    @Test
    fun `the type dropdown never offers the discontinued exit permit`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        // Izin Keluar was dropped (CR-907) and the server rejects it on create, so offering it
        // would only let someone fill the whole form for a guaranteed failure.
        assertFalse(vm.uiState.value.letterTypeOptions.any { it.value == LetterType.EXIT_PERMIT })
    }

    @Test
    fun `the recipient dropdown is built from the server's list`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("user-2", "user-3"), vm.uiState.value.studentOptions.map { it.value })
        assertEquals(listOf("Budi Santoso", "Citra"), vm.uiState.value.studentOptions.map { it.label })
    }

    @Test
    fun `a recipient with no id or no name is dropped rather than shown blank`() = runTest {
        repository.recipientsAnswer = {
            Resource.Success(
                listOf(
                    listRecipients(id = null),
                    listRecipients(id = "user-4", name = null),
                    listRecipients(id = "user-5", name = "Dewi"),
                )
            )
        }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("user-5"), vm.uiState.value.studentOptions.map { it.value })
    }

    @Test
    fun `the applicant is the locked first name and is kept out of the picker`() = runTest {
        repository.recipientsAnswer = {
            Resource.Success(listOf(listRecipients(id = "user-1", name = "Fauzan"), listRecipients(id = "user-2")))
        }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(LetterApplicant("user-1", "Fauzan"), vm.uiState.value.applicant)
        // Offering them here would only let the same person be named twice.
        assertEquals(listOf("user-2"), vm.uiState.value.studentOptions.map { it.value })
    }

    @Test
    fun `a session that cannot be read leaves the form usable, with no locked name`() = runTest {
        userRepository.answer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        assertNull(vm.uiState.value.applicant)
        // Nothing is filtered out, and the request carries only the other names - which the server
        // still accepts, because it writes the applicant in itself.
        assertEquals(listOf("user-2", "user-3"), vm.uiState.value.studentOptions.map { it.value })
    }

    @Test
    fun `a failed recipient read says so instead of leaving an empty dropdown unexplained`() = runTest {
        repository.recipientsAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.studentOptions.isEmpty())
        assertEquals(
            listOf(LetterCreateEffect.ShowToast("Masalah koneksi internet", true)),
            effects
        )
    }

    // ---- searching names on the server (SG-457) ----

    @Test
    fun `the picker opens on the server's first page, for every user`() = runTest {
        viewModel()
        advanceUntilIdle()

        assertEquals(listOf<Pair<String?, LetterType?>>("" to null), repository.recipientQueries)
    }

    @Test
    fun `typing searches the server once the typing stops`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.searchRecipients("Ra")
        advanceTimeBy(100)
        vm.searchRecipients("Rah")
        advanceTimeBy(100)
        vm.searchRecipients("Rahmat")
        advanceUntilIdle()

        // A school past one page holds names the phone never downloaded, so only the server can
        // find them; one read per pause, not per keystroke.
        assertEquals(
            listOf<Pair<String?, LetterType?>>("" to null, "Rahmat" to null),
            repository.recipientQueries
        )
    }

    @Test
    fun `the result replaces the options and is not filtered again on the phone`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        repository.recipientsAnswer = { Resource.Success(listOf(listRecipients(id = "user-9", name = "Rahmat Hidayat"))) }

        vm.searchRecipients("hidayat")
        advanceUntilIdle()

        assertEquals(listOf("user-9"), vm.uiState.value.studentOptions.map { it.value })
        assertFalse(vm.uiState.value.isSearchingRecipients)
    }

    @Test
    fun `choosing Dispensasi asks again with the type, so only students are listed`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateLetterType(LetterType.DISPENSATION)
        advanceUntilIdle()

        assertEquals("" to LetterType.DISPENSATION, repository.recipientQueries.last())
    }

    @Test
    fun `a picked name keeps its label after a search that does not return it`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.updateCcList(listOf(picked("user-2", "Budi Santoso")))
        repository.recipientsAnswer = { Resource.Success(listOf(listRecipients(id = "user-9", name = "Rahmat Hidayat"))) }

        vm.searchRecipients("Rahmat")
        advanceUntilIdle()

        assertEquals(listOf(picked("user-2", "Budi Santoso")), vm.uiState.value.formState.ccList)
    }

    @Test
    fun `the applicant stays out of a search result too`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        repository.recipientsAnswer = {
            Resource.Success(listOf(listRecipients(id = "user-1", name = "Fauzan"), listRecipients(id = "user-9")))
        }

        vm.searchRecipients("a")
        advanceUntilIdle()

        assertEquals(listOf("user-9"), vm.uiState.value.studentOptions.map { it.value })
    }

    // ---- picking a type ----

    @Test
    fun `no offered type stamps a date`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.uiState.value.letterTypeOptions.map { it.value }.forEach { type ->
            val fresh = viewModel()
            advanceUntilIdle()
            fresh.updateLetterType(type)
            assertEquals(type.name, "", fresh.uiState.value.formState.startDate)
            assertEquals(type.name, "", fresh.uiState.value.formState.endDate)
        }
    }

    @Test
    fun `picking a type clears the type error`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.submit()
        advanceUntilIdle()
        assertEquals("Pilih jenis surat", vm.uiState.value.formErrors.letterType)

        vm.updateLetterType(LetterType.CUSTOM)

        assertNull(vm.uiState.value.formErrors.letterType)
    }

    // ---- title and description ----

    @Test
    fun `a short title complains only once something has been typed`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateTitle("")
        assertNull("an untouched field is not an error", vm.uiState.value.formErrors.title)

        vm.updateTitle("ab")
        assertEquals("Minimal 3 karakter", vm.uiState.value.formErrors.title)

        vm.updateTitle("abc")
        assertNull(vm.uiState.value.formErrors.title)
    }

    @Test
    fun `the description is counted in words, not characters`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateDescription(List(100) { "kata" }.joinToString(" "))
        assertNull("100 words is the limit, not past it", vm.uiState.value.formErrors.description)

        vm.updateDescription(List(101) { "kata" }.joinToString(" "))
        assertEquals("Maksimal 100 kata", vm.uiState.value.formErrors.description)
    }

    @Test
    fun `run-together whitespace does not inflate the word count`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        // Split on `\s+`, so newlines and double spaces collapse — 101 separators over 51 words
        // is still 51 words.
        vm.updateDescription(List(51) { "kata" }.joinToString("  \n  "))

        assertNull(vm.uiState.value.formErrors.description)
    }

    // ---- the date range ----

    @Test
    fun `an end date before the start date is refused`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStartDate("2026-08-27")
        vm.selectEndDate("2026-08-26")

        assertEquals(
            "Tanggal selesai tidak boleh kurang dari tanggal mulai",
            vm.uiState.value.formErrors.endDate
        )
    }

    @Test
    fun `ninety days is allowed and ninety-one is not`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStartDate("2026-01-01")
        vm.selectEndDate("2026-04-01") // exactly 90 days later
        assertNull(vm.uiState.value.formErrors.endDate)

        vm.selectEndDate("2026-04-02") // 91
        assertEquals("Rentang tanggal maksimal 90 hari", vm.uiState.value.formErrors.endDate)
    }

    @Test
    fun `moving the start date re-checks the end date that was already chosen`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStartDate("2026-08-20")
        vm.selectEndDate("2026-08-21")
        assertNull(vm.uiState.value.formErrors.endDate)

        vm.selectStartDate("2026-08-25")

        assertEquals(
            "Tanggal selesai tidak boleh kurang dari tanggal mulai",
            vm.uiState.value.formErrors.endDate
        )
    }

    @Test
    fun `choosing a date closes its picker`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.showStartDatePicker()
        assertTrue(vm.uiState.value.isStartDatePickerVisible)
        vm.selectStartDate("2026-08-27")
        assertFalse(vm.uiState.value.isStartDatePickerVisible)

        vm.showEndDatePicker()
        vm.selectEndDate("2026-08-28")
        assertFalse(vm.uiState.value.isEndDatePickerVisible)
    }

    // ---- the time range ----

    @Test
    fun `a return time before the start time is refused`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStartTime("09:00")
        vm.selectEndTime("08:00")

        assertEquals(
            "Waktu kembali tidak boleh kurang dari waktu mulai",
            vm.uiState.value.formErrors.endTime
        )
    }

    @Test
    fun `choosing a time closes its picker`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.showStartTimePicker()
        vm.selectStartTime("08:00")
        assertFalse(vm.uiState.value.isStartTimePickerVisible)

        vm.showEndTimePicker()
        vm.selectEndTime("09:00")
        assertFalse(vm.uiState.value.isEndTimePickerVisible)
    }

    @Test
    fun `dismissing a picker leaves the field untouched`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.showStartDatePicker()
        vm.dismissDatePicker()
        vm.showStartTimePicker()
        vm.dismissTimePicker()

        assertFalse(vm.uiState.value.isStartDatePickerVisible)
        assertFalse(vm.uiState.value.isStartTimePickerVisible)
        assertEquals("", vm.uiState.value.formState.startDate)
        assertEquals("", vm.uiState.value.formState.startTime)
    }

    // ---- attachments ----

    @Test
    fun `an uploaded file is staged under the key the server handed back`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        attach(vm, fileName = "surat.pdf", mimeType = "application/pdf")

        val attachment = vm.uiState.value.formState.attachments.single()
        assertEquals("surat.pdf", attachment.fileName)
        assertEquals("letters/staged/surat.pdf", attachment.key)
        assertEquals("DOCUMENT", attachment.type)
        assertFalse(vm.uiState.value.isUploadingAttachment)
        assertTrue(effects.contains(LetterCreateEffect.ShowToast("Berhasil mengupload lampiran")))
    }

    @Test
    fun `an image is staged as a PHOTO`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        attach(vm, fileName = "bukti.jpg", mimeType = "image/jpeg")

        assertEquals("PHOTO", vm.uiState.value.formState.attachments.single().type)
    }

    @Test
    fun `the fourth file is refused before any URL is asked for`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        repeat(MAX_LETTER_ATTACHMENTS) { attach(vm, fileName = "surat-$it.pdf") }
        vm.pickAttachment(PickedFile.Read("surat-4.pdf", "application/pdf", ByteArray(16)))
        drainUntil { effects.contains(LetterCreateEffect.ShowToast("Maksimal 3 lampiran", true)) }

        assertEquals(MAX_LETTER_ATTACHMENTS, vm.uiState.value.formState.attachments.size)
        // The cap is checked first, so the refused file never costs a presigned-URL round trip.
        coVerify(exactly = MAX_LETTER_ATTACHMENTS) { uploadRepository.createPresignedUrl(any()) }
        assertFalse(
            "a refused pick must not leave the spinner running",
            vm.uiState.value.isUploadingAttachment
        )
    }

    @Test
    fun `a failed presign clears the spinner and says why`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns
            Resource.Error("Ukuran berkas melebihi batas")
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("surat.pdf", "application/pdf", ByteArray(16)))
        drainUntil { !vm.uiState.value.isUploadingAttachment && effects.isNotEmpty() }

        assertTrue(vm.uiState.value.formState.attachments.isEmpty())
        assertTrue(effects.contains(LetterCreateEffect.ShowToast("Ukuran berkas melebihi batas", true)))
    }

    @Test
    fun `a presign with no key is treated as a failure, not as a staged file`() = runTest {
        coEvery { uploadRepository.createPresignedUrl(any()) } returns
            Resource.Success(Presigned(success = true, uploadUrl = "https://storage.test/upload", key = null))
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("surat.pdf", "application/pdf", ByteArray(16)))
        drainUntil { !vm.uiState.value.isUploadingAttachment && effects.isNotEmpty() }

        assertTrue(vm.uiState.value.formState.attachments.isEmpty())
        assertTrue(effects.contains(LetterCreateEffect.ShowToast("Gagal mendapatkan URL upload", true)))
    }

    @Test
    fun `removeAttachment removes by position`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        attach(vm, fileName = "satu.pdf")
        attach(vm, fileName = "dua.pdf")
        attach(vm, fileName = "tiga.pdf")

        vm.removeAttachment(1)

        assertEquals(
            listOf("satu.pdf", "tiga.pdf"),
            vm.uiState.value.formState.attachments.map { it.fileName }
        )
    }

    // ---- validation ----

    @Test
    fun `an attachment is required for every letter type`() = runTest {
        LetterType.entries.forEach { type ->
            val vm = viewModel()
            advanceUntilIdle()
            vm.updateLetterType(type)
            vm.updateTitle("Judul surat")
            vm.updateDescription("Keterangan singkat")
            vm.selectStartDate("2026-08-27")
            vm.selectEndDate("2026-08-28")
            vm.selectStartTime("08:00")
            vm.selectEndTime("09:00")

            vm.submit()
            advanceUntilIdle()

            assertEquals(
                type.name,
                "Lampiran pendukung wajib diunggah",
                vm.uiState.value.formErrors.attachment
            )
            assertFalse(type.name, vm.uiState.value.isSubmitting)
        }

        assertTrue("nothing reached the server", repository.created.isEmpty())
    }

    @Test
    fun `every letter type naming only the applicant is filed`() = runTest {
        // The applicant alone is a whole list of names: Core retired the "someone besides the
        // applicant" rule in CR-908, so no type may be held back for it.
        LetterType.entries.forEach { type ->
            val repository = FakeLetterRepository()
            val vm = LetterCreateViewModel(
                createLetterUseCase = CreateLetterUseCase(repository),
                getUserLettersUseCase = GetUserLettersUseCase(repository),
                getAvailableLetterTypesUseCase = GetAvailableLetterTypesUseCase(),
                createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploadRepository),
                getListrecipientsUseCase = GetListrecipientsUseCase(repository),
                getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
                uploadOkHttpClient = okHttpClient,
            )
            advanceUntilIdle()
            vm.updateLetterType(type)
            vm.updateTitle("Judul surat")
            vm.updateDescription("Keterangan singkat")
            vm.selectStartDate("2026-08-27")
            vm.selectEndDate("2026-08-28")
            vm.selectStartTime("08:00")
            vm.selectEndTime("09:00")
            attach(vm, fileName = "surat.pdf")

            vm.submit()
            advanceUntilIdle()

            assertNull(type.name, vm.uiState.value.formErrors.cc)
            assertEquals(type.name, listOf("user-1"), repository.created.single().recipientIds)
        }
    }

    @Test
    fun `a refusal naming recipientIds lands on the names field, not only in the toast`() = runTest {
        repository.createAnswer = {
            Resource.Error(
                message = "Nama tidak valid",
                fieldErrors = listOf(FieldError("recipientIds", "Nama tidak valid")),
            )
        }
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Nama tidak valid", vm.uiState.value.formErrors.cc)

        vm.updateCcList(listOf(picked("user-3")))

        assertNull(vm.uiState.value.formErrors.cc)
    }

    @Test
    fun `an empty form names every missing field at once`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.updateLetterType(LetterType.CUSTOM)
        vm.submit()
        advanceUntilIdle()

        val errors = vm.uiState.value.formErrors
        assertEquals("Judul surat wajib diisi", errors.title)
        assertEquals("Keterangan wajib diisi", errors.description)
        assertEquals("Tanggal mulai wajib diisi", errors.startDate)
        assertEquals("Tanggal selesai wajib diisi", errors.endDate)
        assertEquals("Waktu mulai wajib diisi", errors.startTime)
        assertEquals("Waktu selesai wajib diisi", errors.endTime)
        assertTrue(effects.contains(LetterCreateEffect.ShowToast("Mohon lengkapi formulir dengan benar", true)))
    }

    @Test
    fun `a type with no period asks for no dates`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateLetterType(LetterType.ACTIVE_STUDENT)
        vm.submit()
        advanceUntilIdle()

        val errors = vm.uiState.value.formErrors
        assertNull("Surat Keterangan Aktif has no period", errors.startDate)
        assertNull(errors.endDate)
        assertNull(errors.startTime)
        assertNull(errors.endTime)
    }

    // ---- submitting ----

    @Test
    fun `a valid form is sent as the ISO the server expects`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.created.single()
        // No time was picked, and dispensation does not ask for one — so midnight, stamped with a
        // `Z` that is a label rather than a conversion.
        assertEquals("2026-08-27T00:00:00.000Z", sent.beginDate)
        assertEquals("2026-08-28T00:00:00.000Z", sent.endDate)
        assertEquals("Permohonan Dispensasi", sent.subject)
        assertEquals("Mengikuti lomba olimpiade sains tingkat provinsi", sent.reason)
        assertEquals("DISPENSATION", sent.letterType)
        // The applicant heads the list, the picked names follow.
        assertEquals(listOf("user-1", "user-2"), sent.recipientIds)
        assertEquals(listOf("letters/staged/surat.pdf"), sent.attachments.map { it.key })
        assertFalse(sent.isPrinted)
    }

    @Test
    fun `a picked time lands in the ISO string`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.updateLetterType(LetterType.CUSTOM)
        vm.updateTitle("Kontrol ke Dokter")
        vm.updateDescription("Kontrol ke dokter")
        vm.selectStartDate("2026-08-27")
        vm.selectEndDate("2026-08-27")
        vm.selectStartTime("08:30")
        vm.selectEndTime("11:45")
        vm.updateCcList(listOf(picked("user-2")))
        vm.updateIsPrinted(true)
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.created.single()
        assertEquals("2026-08-27T08:30:00.000Z", sent.beginDate)
        assertEquals("2026-08-27T11:45:00.000Z", sent.endDate)
        assertEquals("CUSTOM", sent.letterType)
        assertTrue(sent.isPrinted)
    }

    @Test
    fun `a submitted letter says so and then leaves the screen`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            listOf(
                LetterCreateEffect.ShowToast("Surat berhasil diajukan"),
                LetterCreateEffect.NavigateBack,
            ),
            effects.filterNot { it == LetterCreateEffect.ShowToast("Berhasil mengupload lampiran") }
        )
        assertTrue(vm.uiState.value.submitSuccess)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `a refused submission keeps the reader on the form`() = runTest {
        repository.createAnswer = { Resource.Error("Lampiran wajib diisi (E-140002)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Lampiran wajib diisi (E-140002)", vm.uiState.value.error)
        assertFalse(vm.uiState.value.submitSuccess)
        assertFalse(vm.uiState.value.isSubmitting)
        assertTrue(effects.contains(LetterCreateEffect.ShowToast("Lampiran wajib diisi (E-140002)", true)))
    }

    @Test
    fun `a double tap sends one letter, not two`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.created.size)
    }

    @Test
    fun `a failed submission releases the guard so it can be tried again`() = runTest {
        repository.createAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")

        vm.submit()
        advanceUntilIdle()
        repository.createAnswer = { Resource.Success(letter()) }
        vm.submit()
        advanceUntilIdle()

        assertEquals(2, repository.created.size)
        assertTrue(vm.uiState.value.submitSuccess)
    }

    @Test
    fun `clearError clears only the banner`() = runTest {
        repository.createAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillValidDispensation()
        attach(vm, fileName = "surat.pdf")
        vm.submit()
        advanceUntilIdle()

        vm.clearError()

        assertNull(vm.uiState.value.error)
        assertEquals(1, vm.uiState.value.formState.attachments.size)
    }

    @Test
    fun `a file that could not be read says so instead of crashing`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Unreadable("surat.pdf", "application/pdf"))
        advanceUntilIdle()

        assertEquals(
            listOf(LetterCreateEffect.ShowToast("File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi.", true)),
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

        assertEquals(listOf(LetterCreateEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5MB.", true)), effects)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a file over the limit is refused before anything is uploaded`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.Read("surat.pdf", "application/pdf", ByteArray(MAX_LETTER_ATTACHMENT_BYTES.toInt() + 1)))
        advanceUntilIdle()

        assertEquals(listOf(LetterCreateEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5MB.", true)), effects)
        coVerify(exactly = 0) { uploadRepository.createPresignedUrl(any()) }
    }

    @Test
    fun `a file in an unsupported format is refused on its format`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.pickAttachment(PickedFile.TooLarge("surat.docx", "application/msword"))
        advanceUntilIdle()

        assertEquals(listOf(LetterCreateEffect.ShowToast("Format file tidak didukung.", true)), effects)
    }
}
