package com.android.feature.letter.ui.create

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.feature.letter.FakeAttachmentUploader
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.FakeUserRepository
import com.android.feature.letter.alumniType
import com.android.feature.letter.dispensationType
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.Hours
import com.android.feature.letter.domain.model.request.RequestFieldValue
import com.android.feature.letter.domain.usecase.CreateLetterUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.GetRequestTypesUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.letter.data.mapper.LetterMapper
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.goodConductType
import com.android.feature.letter.letter
import com.android.feature.letter.listRecipients
import com.android.feature.letter.picked
import com.android.feature.letter.readFile
import com.android.feature.letter.record
import com.android.feature.letter.silenceAndroidLog
import com.android.feature.letter.ui.request.form.FormKeys
import com.android.feature.letter.ui.upload.AttachmentUploadResult
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
 * Raising a request on the type master: the picker, what the form refuses, and what it finally sends.
 *
 * The uploader is faked, so a "scanned page" is just a picked JPEG; what is under test is where the
 * file lands (its requirement slot) and what the body carries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterCreateViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val userRepository = FakeUserRepository()
    private val uploader = FakeAttachmentUploader()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(dispatcher)
        repository.requestTypesAnswer = { Resource.Success(listOf(goodConductType(), dispensationType(), alumniType())) }
        repository.recipientsAnswer = {
            Resource.Success(listOf(listRecipients(id = "user-2"), listRecipients(id = "user-3", name = "Citra")))
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun viewModel() = LetterCreateViewModel(
        createLetterUseCase = CreateLetterUseCase(repository),
        getRequestTypesUseCase = GetRequestTypesUseCase(repository),
        getListrecipientsUseCase = GetListrecipientsUseCase(repository),
        getCurrentUserUseCase = GetCurrentUserUseCase(userRepository),
        uploader = uploader,
    )

    /** Picks [type], fills the text answers and uploads the required document. */
    private fun kotlinx.coroutines.test.TestScope.openGoodConduct(vm: LetterCreateViewModel, withUpload: Boolean = true) {
        advanceUntilIdle()
        vm.selectType(goodConductType())
        vm.editor.onReason("Melamar beasiswa")
        vm.editor.onAnswer("purpose", "Beasiswa")
        if (withUpload) {
            vm.onFilesPicked("ktp", listOf(readFile("ktp.pdf")))
            advanceUntilIdle()
        }
    }

    // ---- the picker ----

    @Test
    fun `the types load grouped by category under Murid and Alumni`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoadingTypes)
        assertNull(state.typesError)
        assertEquals(CreateStep.PICKER, state.step)
        assertEquals(listOf("Murid", "Alumni"), state.groups.map { it.heading })
        assertEquals(listOf("ltd-good-conduct", "ltd-dispensation"), state.groups[0].types.map { it.id })
        assertEquals(listOf("ltd-alumni"), state.groups[1].types.map { it.id })
    }

    @Test
    fun `a failed load shows its message and a retry loads the types`() = runTest {
        repository.requestTypesAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.typesError)
        assertTrue(vm.uiState.value.types.isEmpty())

        repository.requestTypesAnswer = { Resource.Success(listOf(goodConductType())) }
        vm.loadTypes()
        assertTrue(vm.uiState.value.isLoadingTypes)
        advanceUntilIdle()

        assertNull(vm.uiState.value.typesError)
        assertEquals(1, vm.uiState.value.types.size)
    }

    @Test
    fun `no writable type is an empty state, not an error`() = runTest {
        repository.requestTypesAnswer = { Resource.Success(emptyList()) }
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isTypesEmpty)
        assertNull(vm.uiState.value.typesError)
    }

    @Test
    fun `picking a type opens its form and back returns to the picker`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectType(goodConductType())
        assertEquals(CreateStep.FORM, vm.uiState.value.step)
        assertEquals("ltd-good-conduct", vm.uiState.value.form.type?.id)
        assertEquals(listOf("purpose", "copies"), vm.uiState.value.form.type!!.fields.map { it.key })

        vm.editor.onReason("diisi")
        vm.onBack()
        assertEquals(CreateStep.PICKER, vm.uiState.value.step)
        assertNull(vm.uiState.value.form.type)
        assertEquals("", vm.uiState.value.form.reason)
    }

    @Test
    fun `back from the picker leaves the screen`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onBack()
        advanceUntilIdle()

        assertEquals(listOf<LetterCreateEffect>(LetterCreateEffect.NavigateBack), effects)
    }

    // ---- validation ----

    @Test
    fun `a missing required upload blocks the submit and names the requirement`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm, withUpload = false)
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.created.isEmpty())
        assertEquals("KTP Orang Tua wajib diunggah", vm.uiState.value.errors[FormKeys.upload("ktp")])
        assertFalse(vm.uiState.value.isSubmitting)
        assertTrue(effects.single() is LetterCreateEffect.ShowToast)
    }

    @Test
    fun `an empty form lists every required field at once`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(goodConductType())

        vm.submit()
        advanceUntilIdle()

        assertEquals(
            setOf(FormKeys.REASON, "purpose", FormKeys.upload("ktp")),
            vm.uiState.value.errors.keys,
        )
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `editing a field clears its error`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(goodConductType())
        vm.submit()
        advanceUntilIdle()

        vm.editor.onAnswer("purpose", "Beasiswa")

        assertNull(vm.uiState.value.errors["purpose"])
        assertTrue(vm.uiState.value.errors.containsKey(FormKeys.REASON))
    }

    @Test
    fun `a dated type needs its range`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(dispensationType())
        vm.editor.onReason("Lomba")
        vm.onFilesPicked("proof", listOf(readFile("surat.pdf")))
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(setOf(FormKeys.BEGIN_DATE), vm.uiState.value.errors.keys)
    }

    // ---- uploads ----

    @Test
    fun `scanned pages become PHOTO attachments of the requirement they were scanned for`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(goodConductType())

        vm.onFilesPicked("ktp", listOf(readFile("scan-1.jpg", "image/jpeg"), readFile("scan-2.jpg", "image/jpeg")))
        advanceUntilIdle()

        val files = vm.uiState.value.form.attachmentsFor("ktp")
        assertEquals(listOf("scan-1.jpg", "scan-2.jpg"), files.map { it.fileName })
        assertEquals(listOf("PHOTO", "PHOTO"), files.map { it.type })
        assertTrue(vm.uiState.value.form.extras.isEmpty())
        assertFalse(vm.uiState.value.form.isUploading)
    }

    @Test
    fun `a file picked for no requirement is an extra`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(goodConductType())

        vm.onFilesPicked(null, listOf(readFile("tambahan.pdf")))
        advanceUntilIdle()

        assertEquals(listOf("tambahan.pdf"), vm.uiState.value.form.extras.map { it.fileName })
        assertNull(vm.uiState.value.form.extras.single().requirement)
    }

    @Test
    fun `a refused upload shows the reason and adds nothing`() = runTest {
        uploader.answer = { AttachmentUploadResult.Refused("Ukuran file harus di bawah 2 MB") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(goodConductType())
        val effects = record(vm.effect)

        vm.onFilesPicked("ktp", listOf(readFile("besar.pdf")))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.form.attachments.isEmpty())
        assertFalse(vm.uiState.value.form.isUploading)
        assertEquals(listOf<LetterCreateEffect>(LetterCreateEffect.ShowToast("Ukuran file harus di bawah 2 MB", true)), effects)
    }

    @Test
    fun `no more than ten files in all, counting uploads still running`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(goodConductType())
        val effects = record(vm.effect)

        vm.onFilesPicked("ktp", (1..8).map { readFile("a$it.pdf") })
        vm.onFilesPicked(null, (1..4).map { readFile("b$it.pdf") })
        advanceUntilIdle()

        assertEquals(10, vm.uiState.value.form.attachments.size)
        assertEquals(10, uploader.uploaded.size)
        assertEquals(
            listOf<LetterCreateEffect>(LetterCreateEffect.ShowToast("Maksimal 10 lampiran", true)),
            effects,
        )
    }

    @Test
    fun `a file can be removed again`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)

        vm.editor.onRemoveAttachment(vm.uiState.value.form.attachments.single())

        assertTrue(vm.uiState.value.form.attachments.isEmpty())
    }

    @Test
    fun `submit waits for an upload still in flight`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm, withUpload = false)
        vm.onFilesPicked("ktp", listOf(readFile("ktp.pdf")))
        // Not advanced: the upload has been claimed but has not finished.

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.created.isEmpty())
        assertFalse(vm.uiState.value.isSubmitting)
    }

    // ---- what is sent ----

    @Test
    fun `the body carries the type id, typed answers and the requirement of each file`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)
        vm.editor.onAnswer("copies", "2")
        vm.onFilesPicked(null, listOf(readFile("tambahan.png", "image/png")))
        advanceUntilIdle()
        vm.editor.onPrinted(true)

        vm.submit()
        advanceUntilIdle()

        val sent = repository.created.single()
        assertEquals("ltd-good-conduct", sent.letterTypeId)
        assertNull("a typed request names no legacy kind", sent.letterType)
        assertEquals("Surat Keterangan Kelakuan Baik", sent.subject)
        assertEquals("Melamar beasiswa", sent.reason)
        assertEquals(
            mapOf("purpose" to RequestFieldValue.Text("Beasiswa"), "copies" to RequestFieldValue.Number(2)),
            sent.fieldValues,
        )
        assertEquals(
            listOf(
                LetterAttachment("DOCUMENT", "letters/staged/ktp.pdf", "ktp"),
                LetterAttachment("PHOTO", "letters/staged/tambahan.png", null),
            ),
            sent.attachments,
        )
        assertEquals("", sent.beginDate)
        assertNull(sent.hours)
        assertTrue("an undated type names its applicant alone", sent.recipientIds.isEmpty())
        assertTrue(sent.isPrinted)
    }

    @Test
    fun `a typed subject is sent as typed`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)
        vm.editor.onSubject("Beasiswa Bupati")

        vm.submit()
        advanceUntilIdle()

        assertEquals("Beasiswa Bupati", repository.created.single().subject)
    }

    @Test
    fun `a dated type sends its range, the hours it was given and the applicant first`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(dispensationType())
        vm.editor.onReason("Lomba olimpiade")
        vm.editor.onBeginDate("2026-09-01")
        vm.editor.onEndDate("2026-09-02")
        vm.editor.onUseHours(true)
        vm.editor.onStartTime("07:00")
        vm.editor.onEndTime("09:30")
        vm.editor.onRecipients(listOf(picked("user-2"), picked("user-3", "Citra")))
        vm.onFilesPicked("proof", listOf(readFile("surat.pdf")))
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        val sent = repository.created.single()
        assertEquals("ltd-dispensation", sent.letterTypeId)
        assertEquals("2026-09-01T00:00:00.000Z", sent.beginDate)
        assertEquals("2026-09-02T00:00:00.000Z", sent.endDate)
        assertEquals(Hours("07:00", "09:30"), sent.hours)
        assertEquals(listOf("user-1", "user-2", "user-3"), sent.recipientIds)
    }

    @Test
    fun `hours stay off unless the toggle is on`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectType(dispensationType())
        vm.editor.onReason("Lomba")
        vm.editor.onBeginDate("2026-09-01")
        vm.editor.onEndDate("2026-09-01")
        vm.editor.onStartTime("07:00")
        vm.editor.onEndTime("09:30")
        vm.onFilesPicked("proof", listOf(readFile("surat.pdf")))
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertNull(repository.created.single().hours)
    }

    @Test
    fun `a dispensation lists students only, another dated kind lists everyone`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectType(dispensationType())
        advanceUntilIdle()
        assertEquals(LetterType.DISPENSATION, repository.recipientQueries.last().second)
        assertEquals(listOf("user-2", "user-3"), vm.uiState.value.studentOptions.map { it.value })

        vm.onBack()
        vm.selectType(dispensationType().copy(legacyType = LetterType.DUTY_ASSIGNMENT))
        advanceUntilIdle()
        assertEquals(LetterType.DUTY_ASSIGNMENT, repository.recipientQueries.last().second)
    }

    @Test
    fun `an undated type never asks for recipients`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectType(goodConductType())
        advanceUntilIdle()

        assertTrue(repository.recipientQueries.isEmpty())
    }

    // ---- the answer ----

    @Test
    fun `success shows a toast and leaves, and the screen then refreshes the list`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.submitSuccess)
        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(
            listOf(LetterCreateEffect.ShowToast("Surat berhasil diajukan"), LetterCreateEffect.NavigateBack),
            effects,
        )
    }

    @Test
    fun `server field errors land on the keys of the form`() = runTest {
        repository.createAnswer = {
            Resource.Error(
                "Data tidak valid",
                fieldErrors = listOf(
                    FieldError("fieldValues.purpose", "Tujuan tidak sesuai"),
                    FieldError("attachments", "Dokumen wajib belum diunggah"),
                    FieldError("reason", "Terlalu panjang"),
                    FieldError("subject", "Judul tidak valid"),
                    FieldError("beginDate", "Salah"),
                    FieldError("endDate", "Salah juga"),
                    FieldError("recipientIds", "Nama tidak valid"),
                ),
            )
        }
        val vm = viewModel()
        openGoodConduct(vm)
        val effects = record(vm.effect)

        vm.submit()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(CreateStep.FORM, vm.uiState.value.step)
        assertEquals(
            mapOf(
                "purpose" to "Tujuan tidak sesuai",
                FormKeys.ATTACHMENTS to "Dokumen wajib belum diunggah",
                FormKeys.REASON to "Terlalu panjang",
                FormKeys.SUBJECT to "Judul tidak valid",
                FormKeys.BEGIN_DATE to "Salah",
                FormKeys.END_DATE to "Salah juga",
                FormKeys.RECIPIENTS to "Nama tidak valid",
            ),
            vm.uiState.value.errors,
        )
        // A good-conduct form has no date or name input: the first error that points at nothing is the toast.
        assertEquals(listOf<LetterCreateEffect>(LetterCreateEffect.ShowToast("Salah", true)), effects)
    }

    @Test
    fun `a refusal that points at no input still reaches the user as a toast`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)
        val effects = record(vm.effect)

        repository.createAnswer = {
            Resource.Error("Data tidak valid", fieldErrors = listOf(FieldError("recipientIds", "Minimal harus ada 1 orang")))
        }
        vm.submit()
        advanceUntilIdle()
        assertEquals(listOf<LetterCreateEffect>(LetterCreateEffect.ShowToast("Minimal harus ada 1 orang", true)), effects)

        repository.createAnswer = { Resource.Error("Terjadi kesalahan server") }
        vm.submit()
        advanceUntilIdle()
        assertEquals(LetterCreateEffect.ShowToast("Terjadi kesalahan server", true), effects.last())
    }

    @Test
    fun `a type of its own sends no recipientIds at all`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)

        vm.submit()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), repository.created.single().recipientIds)
        assertNull(LetterMapper.toRequest(repository.created.single()).recipientIds)
    }

    @Test
    fun `an upload that finishes after the type changed lands on neither form`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        uploader.gate = gate
        vm.selectType(goodConductType())
        vm.onFilesPicked("ktp", listOf(readFile("ktp.pdf")))
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.form.pendingCount)

        vm.onBack()
        vm.selectType(dispensationType())
        gate.complete(Unit)
        advanceUntilIdle()

        val form = vm.uiState.value.form
        assertEquals("ltd-dispensation", form.type?.id)
        assertEquals(emptyList<Any>(), form.attachments)
        assertEquals(0, form.pendingCount)
    }

    @Test
    fun `a second tap while the first request is running sends nothing more`() = runTest {
        val vm = viewModel()
        openGoodConduct(vm)

        vm.submit()
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.created.size)
    }

    @Test
    fun `after a failure the form can be sent again`() = runTest {
        repository.createAnswer = { Resource.Error("Gangguan") }
        val vm = viewModel()
        openGoodConduct(vm)
        vm.submit()
        advanceUntilIdle()

        repository.createAnswer = { Resource.Success(letter()) }
        vm.submit()
        advanceUntilIdle()

        assertEquals(2, repository.created.size)
        assertTrue(vm.uiState.value.submitSuccess)
    }
}
