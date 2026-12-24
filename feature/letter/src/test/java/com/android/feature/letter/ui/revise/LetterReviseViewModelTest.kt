package com.android.feature.letter.ui.revise

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.time.SchoolTimeZone
import com.android.feature.letter.FakeAttachmentUploader
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.data.mapper.LetterMapper
import com.android.feature.letter.domain.model.History
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.UserInfo
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.dispensationType
import com.android.feature.letter.goodConductType
import com.android.feature.letter.letter
import com.android.feature.letter.letterDetail
import com.android.feature.letter.listRecipients
import com.android.feature.letter.readFile
import com.android.feature.letter.record
import com.android.feature.letter.silenceAndroidLog
import com.android.feature.letter.ui.request.form.FormAttachment
import com.android.feature.letter.ui.request.form.FormKeys
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
 * Fixing a returned request: the form is rebuilt from the letter's own type and answers, TU's
 * remarks show next to what they are about, and RESUBMIT carries the whole of it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterReviseViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val uploader = FakeAttachmentUploader()
    private val schoolTimeZone = SchoolTimeZone(school = { null })
    private val gson = com.google.gson.GsonBuilder()
        .registerTypeAdapterFactory(com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory())
        .create()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(dispatcher)
        repository.recipientsAnswer = { Resource.Success(listOf(listRecipients(id = "user-2"))) }
        repository.detailAnswer = { Resource.Success(typedDetail()) }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun viewModel() = LetterReviseViewModel(
        getLetterDetailUseCase = GetLetterDetailUseCase(repository),
        updateLetterUseCase = UpdateLetterUseCase(repository),
        getListrecipientsUseCase = GetListrecipientsUseCase(repository),
        uploader = uploader,
        schoolTimeZone = schoolTimeZone,
    )

    private val revisionEntry = History(
        status = "REVISION",
        timestamp = "2026-08-30T08:00:00.000Z",
        note = "Lengkapi dokumen",
        items = listOf(
            RevisionItem("Tujuan Surat", "Terlalu singkat"),
            RevisionItem("ktp orang tua ", "Foto buram"),
            RevisionItem("Tanda tangan", "Tidak ada di form"),
        ),
    )

    private fun typedDetail(): LetterDetail = letterDetail(
        subject = "Kelakuan Baik",
        letterType = "CUSTOM",
        status = "REVISION",
        beginDate = null,
        endDate = null,
        attachments = listOf(
            LetterAttachment("DOCUMENT", "letters/2026/ktp.pdf", "ktp"),
            LetterAttachment("DOCUMENT", "letters/2026/lain.pdf", null),
        ),
        recipients = listOf(UserInfo("user-1", "Fauzan")),
        history = listOf(History(status = "PENDING", timestamp = "2026-08-27T08:00:00.000Z"), revisionEntry),
        type = goodConductType(),
    ).copy(
        fieldValues = mapOf(
            "purpose" to RequestFieldValue.Text("Beasiswa"),
            "copies" to RequestFieldValue.Number(2),
        ),
    )

    private fun datedDetail(): LetterDetail = letterDetail(
        letterType = "DISPENSATION",
        status = "REVISION",
        beginDate = "2026-09-01T00:00:00.000Z",
        endDate = "2026-09-02T00:00:00.000Z",
        attachments = listOf(LetterAttachment("DOCUMENT", "letters/2026/bukti.pdf", "proof")),
        recipients = listOf(UserInfo("user-1", "Fauzan"), UserInfo("user-2", "Budi Santoso")),
        history = listOf(revisionEntry),
        type = dispensationType(),
    ).copy(hours = Hours("07:00", "09:30"))

    /** Filed on the web: the days are the school's midnights, so 26 Nov in WITA is stored as 16:00Z of the 25th. */
    private fun webDetail(begin: String, end: String): LetterDetail =
        datedDetail().copy(beginDate = begin, endDate = end, hours = null)

    private fun legacyDetail(): LetterDetail = letterDetail(
        subject = "Izin Sakit",
        letterType = "CUSTOM",
        status = "REVISION",
        beginDate = "2026-08-28T07:00:00.000Z",
        endDate = "2026-08-29T15:30:00.000Z",
        attachments = listOf(LetterAttachment("DOCUMENT", "letters/2026/surat.pdf")),
        history = listOf(History(status = "REVISION", timestamp = "2026-08-30T08:00:00.000Z", note = "Perjelas")),
    )

    private fun TestScope.loaded(): LetterReviseViewModel {
        val vm = viewModel()
        vm.loadLetter("letter-1")
        advanceUntilIdle()
        return vm
    }

    // ---- the form from the letter ----

    @Test
    fun `a typed letter rebuilds its form from the type and the stored answers`() = runTest {
        val vm = loaded()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("ltd-good-conduct", state.form.type?.id)
        assertEquals("Kelakuan Baik", state.form.subject)
        assertEquals("Mengikuti lomba olimpiade sains tingkat provinsi", state.form.reason)
        assertEquals("Beasiswa", state.form.answer("purpose"))
        assertEquals("2", state.form.answer("copies"))
        assertEquals(listOf("letter-1"), repository.detailCalls)
    }

    @Test
    fun `files are grouped by requirement and the rest are extras`() = runTest {
        val vm = loaded()

        val form = vm.uiState.value.form
        assertEquals(listOf("ktp.pdf"), form.attachmentsFor("ktp").map { it.fileName })
        assertEquals("letters/2026/ktp.pdf", form.attachmentsFor("ktp").single().key)
        assertEquals(listOf("lain.pdf"), form.extras.map { it.fileName })
    }

    @Test
    fun `a dated letter prefills range, hours and the names minus the applicant`() = runTest {
        repository.detailAnswer = { Resource.Success(datedDetail()) }
        val vm = loaded()

        val form = vm.uiState.value.form
        assertEquals("2026-09-01", form.beginDate)
        assertEquals("2026-09-02", form.endDate)
        assertTrue(form.useHours)
        assertEquals("07:00", form.startTime)
        assertEquals("09:30", form.endTime)
        assertEquals(listOf("user-2"), form.recipients.map { it.value })
        assertEquals("user-1", vm.uiState.value.applicant?.id)
        assertEquals(LetterType.DISPENSATION, vm.uiState.value.recipientLetterType)
    }

    @Test
    fun `the banner carries the latest REVISION note and its items`() = runTest {
        val vm = loaded()

        val state = vm.uiState.value
        assertTrue(state.hasTuNotes)
        assertEquals("Lengkapi dokumen", state.tuNote)
        assertEquals(revisionEntry.items, state.tuItems)
    }

    @Test
    fun `an item shows under the field or requirement it names, ignoring case and spaces`() = runTest {
        val vm = loaded()

        assertEquals(
            mapOf("purpose" to "Terlalu singkat", FormKeys.upload("ktp") to "Foto buram"),
            vm.uiState.value.itemNotes,
        )
    }

    @Test
    fun `an older REVISION entry is not the banner when a newer one exists`() = runTest {
        val newer = revisionEntry.copy(timestamp = "2026-09-02T08:00:00.000Z", note = "Sekali lagi", items = emptyList())
        repository.detailAnswer = { Resource.Success(typedDetail().copy(history = listOf(newer, revisionEntry))) }
        val vm = loaded()

        assertEquals("Sekali lagi", vm.uiState.value.tuNote)
        assertTrue(vm.uiState.value.tuItems.isEmpty())
    }

    @Test
    fun `a letter that was never returned has no banner`() = runTest {
        repository.detailAnswer = { Resource.Success(typedDetail().copy(history = emptyList())) }
        val vm = loaded()

        assertFalse(vm.uiState.value.hasTuNotes)
    }

    @Test
    fun `a failed read shows the message and a missing letter says so`() = runTest {
        repository.detailAnswer = { Resource.Error("Surat tidak ditemukan") }
        val failed = loaded()
        assertEquals("Surat tidak ditemukan", failed.uiState.value.error)
        assertFalse(failed.uiState.value.isLoading)

        repository.detailAnswer = { com.android.feature.letter.successWithNoData() }
        val missing = loaded()
        assertEquals("Data surat tidak ditemukan", missing.uiState.value.error)
    }

    // ---- RESUBMIT ----

    @Test
    fun `resubmit carries the whole form, every file and the action`() = runTest {
        val vm = loaded()
        vm.editor.onAnswer("purpose", "Beasiswa Bupati")

        vm.submit()
        advanceUntilIdle()

        val (id, sent) = repository.updated.single()
        assertEquals("letter-1", id)
        assertEquals("RESUBMIT", sent.actions)
        assertEquals("Kelakuan Baik", sent.subject)
        assertEquals(
            mapOf("purpose" to RequestFieldValue.Text("Beasiswa Bupati"), "copies" to RequestFieldValue.Number(2)),
            sent.fieldValues,
        )
        assertEquals(
            listOf(
                LetterAttachment("DOCUMENT", "letters/2026/ktp.pdf", "ktp"),
                LetterAttachment("DOCUMENT", "letters/2026/lain.pdf", null),
            ),
            sent.attachments,
        )
        assertNull(sent.hours)
        assertFalse(sent.clearHours)
        assertEquals("", sent.beginDate)
        assertTrue(sent.recipientIds.isEmpty())
        // A type of its own names nobody: the body leaves the key out, `[]` would be a 400 (minItems 1).
        assertNull(LetterMapper.toRequest(sent).recipientIds)
    }

    @Test
    fun `turning the set hours off sends hours as an explicit null, leaving them alone omits it`() = runTest {
        repository.detailAnswer = { Resource.Success(datedDetail()) }
        val cleared = loaded()
        cleared.editor.onUseHours(false)
        cleared.submit()
        advanceUntilIdle()
        assertTrue(repository.updated.last().second.clearHours)
        val body = gson.toJsonTree(LetterMapper.toRequest(repository.updated.last().second)).asJsonObject
        assertTrue(body.get("hours").isJsonNull)

        repository.updated.clear()
        val kept = loaded()
        kept.submit()
        advanceUntilIdle()
        assertFalse(repository.updated.last().second.clearHours)
        assertEquals(Hours("07:00", "09:30"), repository.updated.last().second.hours)

        repository.updated.clear()
        repository.detailAnswer = { Resource.Success(datedDetail().copy(hours = null)) }
        val none = loaded()
        none.submit()
        advanceUntilIdle()
        val noBody = gson.toJsonTree(LetterMapper.toRequest(repository.updated.last().second)).asJsonObject
        assertFalse(noBody.has("hours"))
    }

    @Test
    fun `a refusal that points at no input of the form is shown as a toast`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        repository.updateAnswer = {
            Resource.Error("Data tidak valid", fieldErrors = listOf(FieldError("recipientIds", "Minimal harus ada 1 orang")))
        }

        vm.submit()
        advanceUntilIdle()

        assertTrue(LetterReviseEffect.ShowToast("Minimal harus ada 1 orang", true) in effects)
    }

    @Test
    fun `a dated resubmit sends range, hours and the applicant first`() = runTest {
        repository.detailAnswer = { Resource.Success(datedDetail()) }
        val vm = loaded()
        vm.editor.onEndDate("2026-09-03")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("2026-09-01T00:00:00.000Z", sent.beginDate)
        assertEquals("2026-09-03T00:00:00.000Z", sent.endDate)
        assertEquals(Hours("07:00", "09:30"), sent.hours)
        assertEquals(listOf("user-1", "user-2"), sent.recipientIds)
    }

    @Test
    fun `a new file for a requirement is sent beside the kept ones`() = runTest {
        val vm = loaded()
        vm.onFilesPicked("photo", listOf(readFile("foto.jpg", "image/jpeg")))
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals(
            LetterAttachment("PHOTO", "letters/staged/foto.jpg", "photo"),
            sent.attachments.last(),
        )
        assertEquals(3, sent.attachments.size)
    }

    @Test
    fun `removing the required document blocks the resubmit`() = runTest {
        val vm = loaded()
        vm.editor.onRemoveAttachment(FormAttachment("ktp.pdf", "letters/2026/ktp.pdf", "DOCUMENT", "ktp"))
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.updated.isEmpty())
        assertEquals("KTP Orang Tua wajib diunggah", vm.uiState.value.errors[FormKeys.upload("ktp")])
        assertTrue(effects.single() is LetterReviseEffect.ShowToast)
    }

    @Test
    fun `server field errors land on the form`() = runTest {
        repository.updateAnswer = {
            Resource.Error("Data tidak valid", fieldErrors = listOf(FieldError("fieldValues.purpose", "Tujuan tidak sesuai")))
        }
        val vm = loaded()

        vm.submit()
        advanceUntilIdle()

        assertEquals("Tujuan tidak sesuai", vm.uiState.value.errors["purpose"])
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `success leaves after the toast`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.submitSuccess)
        assertEquals(
            listOf(LetterReviseEffect.ShowToast("Perbaikan surat berhasil dikirim"), LetterReviseEffect.NavigateBack),
            effects,
        )
    }

    @Test
    fun `a second tap while the first request runs sends nothing more`() = runTest {
        val vm = loaded()

        vm.submit()
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.updated.size)
    }

    @Test
    fun `a request that changed meanwhile toasts and loads the letter again`() = runTest {
        repository.updateAnswer = { Resource.Error("Pengajuan sudah berubah", code = "E-350018") }
        val vm = loaded()
        vm.editor.onAnswer("purpose", "ubahan saya")
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("letter-1", "letter-1"), repository.detailCalls)
        assertEquals(listOf<LetterReviseEffect>(LetterReviseEffect.ShowToast("Pengajuan sudah berubah", true)), effects)
        assertEquals("the form shows what the server holds now", "Beasiswa", vm.uiState.value.form.answer("purpose"))
        assertFalse(vm.uiState.value.isSubmitting)
    }

    @Test
    fun `another failure does not reload`() = runTest {
        repository.updateAnswer = { Resource.Error("Gangguan", code = "E-350006") }
        val vm = loaded()

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("letter-1"), repository.detailCalls)
    }

    // ---- a letter filed on the web ----

    @Test
    fun `a letter filed on the web opens with the days picked there, in every school zone`() = runTest {
        listOf("Asia/Jakarta" to "17", "Asia/Makassar" to "16", "Asia/Jayapura" to "15").forEach { (zone, hour) ->
            schoolTimeZone.onSchoolZone(zone)
            repository.detailAnswer = {
                Resource.Success(webDetail("2026-11-25T$hour:00:00.000Z", "2026-11-26T$hour:00:00.000Z"))
            }

            val form = loaded().uiState.value.form

            assertEquals(zone, "2026-11-26", form.beginDate)
            assertEquals(zone, "2026-11-27", form.endDate)
        }
    }

    @Test
    fun `dates left alone go back exactly as the web stored them`() = runTest {
        repository.detailAnswer = {
            Resource.Success(webDetail("2026-11-25T22:45:00.000Z", "2026-11-26T16:00:00.000Z"))
        }
        val vm = loaded()
        assertEquals("2026-11-26", vm.uiState.value.form.beginDate)
        // The school's zone arrives while the form is open: what it shows was read in the old one.
        schoolTimeZone.onSchoolZone("Asia/Jakarta")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("2026-11-25T22:45:00.000Z", sent.beginDate)
        assertEquals("2026-11-26T16:00:00.000Z", sent.endDate)
    }

    @Test
    fun `a new end date beside a kept web begin date is sent as the day picked`() = runTest {
        repository.detailAnswer = {
            Resource.Success(webDetail("2026-11-25T16:00:00.000Z", "2026-11-26T16:00:00.000Z"))
        }
        val vm = loaded()
        vm.editor.onEndDate("2026-11-28")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("2026-11-25T16:00:00.000Z", sent.beginDate)
        assertEquals("2026-11-28T00:00:00.000Z", sent.endDate)
    }

    @Test
    fun `a begin date moved onto a kept web end date does not send a reversed range`() = runTest {
        // 26 to 27 Nov shortened to the 27th alone: next to the web's 26T16:00Z a new 27T00:00Z would come after it.
        repository.detailAnswer = {
            Resource.Success(webDetail("2026-11-25T16:00:00.000Z", "2026-11-26T16:00:00.000Z"))
        }
        val vm = loaded()
        vm.editor.onBeginDate("2026-11-27")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("2026-11-27T00:00:00.000Z", sent.beginDate)
        assertEquals("2026-11-27T00:00:00.000Z", sent.endDate)
    }

    @Test
    fun `ninety days beside a kept web begin date stay within the server's limit`() = runTest {
        // 26 Nov plus 90 days is 24 Feb. From the web's midnight, eight hours earlier, it would be more than 90.
        repository.detailAnswer = {
            Resource.Success(webDetail("2026-11-25T16:00:00.000Z", "2026-11-26T16:00:00.000Z"))
        }
        val vm = loaded()
        vm.editor.onEndDate("2027-02-24")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("2026-11-26T00:00:00.000Z", sent.beginDate)
        assertEquals("2027-02-24T00:00:00.000Z", sent.endDate)
    }

    // ---- a letter of the older contract ----

    @Test
    fun `a letter without a type keeps the flat form`() = runTest {
        repository.detailAnswer = { Resource.Success(legacyDetail()) }
        val vm = loaded()

        val form = vm.uiState.value.form
        assertNull(form.type)
        assertEquals("Izin Sakit", form.subject)
        assertTrue(form.datesRequired)
        assertEquals("2026-08-28", form.beginDate)
        assertEquals(LetterType.CUSTOM, vm.uiState.value.recipientLetterType)
        assertEquals("Perjelas", vm.uiState.value.tuNote)
        assertTrue(vm.uiState.value.itemNotes.isEmpty())
    }

    @Test
    fun `an older letter needs a title and resubmits without answers, keeping its stamps`() = runTest {
        repository.detailAnswer = { Resource.Success(legacyDetail()) }
        val vm = loaded()
        vm.editor.onSubject("")
        vm.submit()
        advanceUntilIdle()
        assertTrue(repository.updated.isEmpty())
        assertEquals("Judul wajib diisi", vm.uiState.value.errors[FormKeys.SUBJECT])

        vm.editor.onSubject("Izin Sakit Revisi")
        vm.editor.onReason("Demam tinggi")
        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("Izin Sakit Revisi", sent.subject)
        assertEquals("Demam tinggi", sent.reason)
        assertNull(sent.fieldValues)
        assertNull(sent.hours)
        assertEquals("2026-08-28T07:00:00.000Z", sent.beginDate)
        assertEquals("2026-08-29T15:30:00.000Z", sent.endDate)
        assertEquals(listOf(LetterAttachment("DOCUMENT", "letters/2026/surat.pdf")), sent.attachments)
    }

    @Test
    fun `changing a date of an older letter restamps it at midnight`() = runTest {
        repository.detailAnswer = { Resource.Success(legacyDetail()) }
        val vm = loaded()
        vm.editor.onEndDate("2026-08-31")

        vm.submit()
        advanceUntilIdle()

        val sent = repository.updated.single().second
        assertEquals("2026-08-28T07:00:00.000Z", sent.beginDate)
        assertEquals("2026-08-31T00:00:00.000Z", sent.endDate)
    }

    @Test
    fun `an older letter with no files can still be sent`() = runTest {
        repository.detailAnswer = { Resource.Success(legacyDetail().copy(attachments = emptyList())) }
        val vm = loaded()

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.updated.single().second.attachments.isEmpty())
    }

    @Test
    fun `submit before a letter is loaded is refused`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf<LetterReviseEffect>(LetterReviseEffect.ShowToast("ID Surat tidak valid", true)), effects)
        assertTrue(repository.updated.isEmpty())
        assertTrue(letter().id != null)
    }
}
