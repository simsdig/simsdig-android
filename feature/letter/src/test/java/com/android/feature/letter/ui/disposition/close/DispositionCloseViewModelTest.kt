package com.android.feature.letter.ui.disposition.close

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.upload.Presigned
import com.android.core.common.upload.UploadRepository
import com.android.feature.letter.FakeDispositionRepository
import com.android.feature.letter.can
import com.android.feature.letter.dispositionView
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.usecase.disposition.CloseDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetIncomingLetterUseCase
import com.android.feature.letter.domain.usecase.disposition.GetLetterDispositionUseCase
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import com.android.feature.letter.incomingLetter
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.record
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DispositionCloseViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDispositionRepository()
    private val uploads: UploadRepository = mockk()
    private val client: OkHttpClient = mockk()
    private val call: Call = mockk()
    private var putAccepted = true
    private val presigned = mutableListOf<CreatePresigned>()
    private var compressed: ByteArray? = ByteArray(10)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository.letterAnswer = { Resource.Success(incomingLetter()) }
        repository.viewAnswer = { Resource.Success(dispositionView(can = can(close = true))) }
        coEvery { uploads.createPresignedUrl(any()) } answers {
            val request = firstArg<CreatePresigned>()
            presigned += request
            Resource.Success(Presigned(success = true, uploadUrl = "https://storage.test/${request.fileName}", key = "staged/${request.fileName}"))
        }
        every { client.newCall(any()) } returns call
        every { call.execute() } answers {
            Response.Builder()
                .request(Request.Builder().url("https://storage.test/x").build())
                .protocol(Protocol.HTTP_1_1)
                .code(if (putAccepted) 200 else 500)
                .message("")
                .body("".toResponseBody(null))
                .build()
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DispositionCloseViewModel(
        savedStateHandle = SavedStateHandle(mapOf(LetterRoutes.INCOMING_LETTER_ID_ARG to "il-1")),
        getIncomingLetter = GetIncomingLetterUseCase(repository),
        getLetterDisposition = GetLetterDispositionUseCase(repository),
        closeDisposition = CloseDispositionUseCase(repository),
        getRecipientOptions = GetRecipientOptionsUseCase(repository),
        createPresignedUrl = CreatePresignedUrlUseCase(uploads),
        uploadOkHttpClient = client,
        workDispatcher = dispatcher,
        compressImage = { compressed },
    )

    private fun picked(name: String, mime: String, size: Int = 100) = PickedFile.Read(name, mime, ByteArray(size))

    // --- the options and the validation per result

    @Test
    fun `an ordinary letter offers all four results and a data request only Dibalas`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(
            listOf(DispositionResult.REPLIED, DispositionResult.ASSIGNED, DispositionResult.EXECUTED, DispositionResult.ARCHIVED),
            vm.uiState.value.resultOptions,
        )

        repository.letterAnswer = { Resource.Success(incomingLetter(letterTypeId = "ltd-incoming-data-request")) }
        val dataVm = viewModel()
        advanceUntilIdle()
        assertEquals(listOf(DispositionResult.REPLIED), dataVm.uiState.value.resultOptions)

        dataVm.onResultChange(DispositionResult.ARCHIVED)
        assertEquals(DispositionResult.REPLIED, dataVm.uiState.value.result)
    }

    @Test
    fun `Dibalas needs poin jawaban`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.submit()
        advanceUntilIdle()

        assertEquals(setOf(CloseField.POINTS), vm.uiState.value.errors.keys)
        assertTrue(repository.closed.isEmpty())
    }

    @Test
    fun `a loan needs a decision to be answered, and a plain letter does not`() = runTest(dispatcher) {
        repository.letterAnswer = { Resource.Success(incomingLetter(followUpEffect = "ROOM_BOOKING")) }
        val vm = viewModel()
        advanceUntilIdle()
        vm.onPointsChange("Aula tersedia")

        assertTrue(vm.uiState.value.needsDecision)
        assertEquals(listOf("Diizinkan", "Ditolak"), vm.uiState.value.decisionOptions.map { it.second })
        vm.submit()
        advanceUntilIdle()
        assertEquals(setOf(CloseField.DECISION), vm.uiState.value.errors.keys)

        vm.onDecisionChange(Decision.GRANTED)
        vm.submit()
        advanceUntilIdle()
        assertEquals(
            listOf("d-1" to CloseDisposition.Replied("Aula tersedia", Decision.GRANTED)),
            repository.closed,
        )
    }

    @Test
    fun `a data request reads Dilayani and Ditolak and also needs a decision`() = runTest(dispatcher) {
        repository.letterAnswer = { Resource.Success(incomingLetter(letterTypeId = "ltd-incoming-data-request")) }
        val vm = viewModel()
        advanceUntilIdle()
        vm.onPointsChange("Data disiapkan")

        assertEquals(listOf("Dilayani", "Ditolak"), vm.uiState.value.decisionOptions.map { it.second })
        vm.submit()
        advanceUntilIdle()
        assertEquals(setOf(CloseField.DECISION), vm.uiState.value.errors.keys)
    }

    @Test
    fun `a plain Dibalas sends no decision even if one was picked before switching`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onPointsChange("Sudah dibalas")
        vm.onDecisionChange(Decision.DECLINED)

        vm.submit()
        advanceUntilIdle()

        assertEquals(CloseDisposition.Replied("Sudah dibalas", null), repository.closed.single().second)
    }

    @Test
    fun `Ditugaskan needs at least one assignee and sends their ids`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onResultChange(DispositionResult.ASSIGNED)
        vm.onPointsChange("Tolong dikerjakan")

        vm.submit()
        advanceUntilIdle()
        assertEquals(setOf(CloseField.ASSIGNEES), vm.uiState.value.errors.keys)
        assertTrue(repository.closed.isEmpty())

        vm.onAssigneeToggle(Person("u-3", "Pak Dedi"))
        vm.onAssigneeToggle(Person("u-4", "Bu Sari"))
        vm.onAssigneeToggle(Person("u-3", "Pak Dedi"))
        vm.submit()
        advanceUntilIdle()

        assertEquals(CloseDisposition.Assigned("Tolong dikerjakan", listOf("u-4")), repository.closed.single().second)
    }

    @Test
    fun `no more than 50 assignees can be added`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        repeat(MAX_ASSIGNEES + 1) { vm.onAssigneeToggle(Person("u-$it", "Orang $it")) }
        advanceUntilIdle()

        assertEquals(MAX_ASSIGNEES, vm.uiState.value.assignees.size)
        assertTrue(effects.any { it is DispositionCloseEffect.ShowToast })
    }

    @Test
    fun `Dilaksanakan needs a note, and the proofs are optional`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onResultChange(DispositionResult.EXECUTED)

        vm.submit()
        advanceUntilIdle()
        assertEquals(setOf(CloseField.NOTE), vm.uiState.value.errors.keys)

        vm.onNoteChange("Sudah dilaksanakan")
        vm.submit()
        advanceUntilIdle()
        assertEquals(CloseDisposition.Executed("Sudah dilaksanakan", emptyList()), repository.closed.single().second)
    }

    @Test
    fun `Diarsip takes an optional note and a blank one is sent as null`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onResultChange(DispositionResult.ARCHIVED)
        vm.onNoteChange("  ")

        assertEquals("Sudah diketahui", vm.uiState.value.submitLabel)
        vm.submit()
        advanceUntilIdle()

        assertEquals(CloseDisposition.Archived(null), repository.closed.single().second)
    }

    @Test
    fun `the submit label for Dibalas and Ditugaskan sends the points to TU`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals("Kirim ke TU untuk dibuatkan balasan", vm.uiState.value.submitLabel)
        vm.onResultChange(DispositionResult.ASSIGNED)
        assertEquals("Kirim ke TU untuk dibuatkan balasan", vm.uiState.value.submitLabel)
    }

    @Test
    fun `a server field error lands on its field and the form stays`() = runTest(dispatcher) {
        repository.closeAnswer = {
            Resource.Error(
                "Petugas tidak valid",
                fieldErrors = listOf(FieldError("assigneeIds", "Akun tidak aktif"), FieldError("_root", "x")),
            )
        }
        val vm = viewModel()
        advanceUntilIdle()
        vm.onResultChange(DispositionResult.ASSIGNED)
        vm.onPointsChange("Poin")
        vm.onAssigneeToggle(Person("u-3", "Pak Dedi"))

        vm.submit()
        advanceUntilIdle()

        assertEquals(mapOf(CloseField.ASSIGNEES to "Akun tidak aktif"), vm.uiState.value.errors)
        assertEquals(false, vm.uiState.value.isSubmitting)
    }

    @Test
    fun `success tells the screen it is done`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)
        vm.onPointsChange("Poin")

        vm.submit()
        advanceUntilIdle()

        assertTrue(DispositionCloseEffect.Done in effects)
    }

    // --- proofs

    @Test
    fun `a PDF uploads as a DOCUMENT with the DISPOSITION presign type and its key goes in the payload`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onResultChange(DispositionResult.EXECUTED)
        vm.onNoteChange("Selesai")

        vm.onFilePicked(picked("notulen.pdf", "application/pdf"))
        advanceUntilIdle()
        vm.submit()
        advanceUntilIdle()

        val request = presigned.single()
        assertEquals("DISPOSITION", request.type)
        assertEquals("application/pdf", request.fileType)
        assertEquals(
            CloseDisposition.Executed("Selesai", listOf(DispositionFile(DispositionFileType.DOCUMENT, "staged/notulen.pdf"))),
            repository.closed.single().second,
        )
    }

    @Test
    fun `several picks get distinct ids and never exceed the cap`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        repeat(MAX_PROOFS + 3) { vm.onFilePicked(picked("b$it.pdf", "application/pdf")) }
        advanceUntilIdle()

        val proofs = vm.uiState.value.proofs
        assertEquals(MAX_PROOFS, proofs.size)
        assertEquals(MAX_PROOFS, proofs.map { it.id }.toSet().size)
        assertEquals(3, effects.count { it == DispositionCloseEffect.ShowToast("Maksimal $MAX_PROOFS berkas") })
    }

    @Test
    fun `a PDF over 2 MiB is refused without uploading`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onFilePicked(picked("besar.pdf", "application/pdf", size = 2 * 1024 * 1024 + 1))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.proofs.isEmpty())
        assertTrue(presigned.isEmpty())
        assertEquals(listOf<DispositionCloseEffect>(DispositionCloseEffect.ShowToast("Ukuran PDF maksimal 2 MB")), effects.toList())
    }

    @Test
    fun `a large image is compressed first and uploads as a PHOTO named jpg`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onFilePicked(picked("foto.png", "image/png", size = 3 * 1024 * 1024))
        advanceUntilIdle()

        val request = presigned.single()
        assertEquals("foto.jpg", request.fileName)
        assertEquals("image/jpeg", request.fileType)
        assertEquals(10L, request.fileSize)
        val proof = vm.uiState.value.proofs.single()
        assertEquals(DispositionFileType.PHOTO, proof.type)
        assertEquals(ProofStatus.DONE, proof.status)
    }

    @Test
    fun `a small image is uploaded as it is`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onFilePicked(picked("kecil.jpg", "image/jpeg", size = 500))
        advanceUntilIdle()

        assertEquals(500L, presigned.single().fileSize)
    }

    @Test
    fun `an image that cannot be shrunk is dropped with a toast`() = runTest(dispatcher) {
        compressed = null
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onFilePicked(picked("foto.jpg", "image/jpeg", size = 3 * 1024 * 1024))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.proofs.isEmpty())
        assertTrue(effects.single() is DispositionCloseEffect.ShowToast)
    }

    @Test
    fun `a failed PUT drops the file and says so`() = runTest(dispatcher) {
        putAccepted = false
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onFilePicked(picked("notulen.pdf", "application/pdf"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.proofs.isEmpty())
        assertEquals(DispositionCloseEffect.ShowToast("Gagal mengunggah berkas ke server"), effects.single())
    }

    @Test
    fun `a refused presign drops the file with the server's message`() = runTest(dispatcher) {
        coEvery { uploads.createPresignedUrl(any()) } returns Resource.Error("Berkas melebihi 2 MB")
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onFilePicked(picked("notulen.pdf", "application/pdf"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.proofs.isEmpty())
        assertEquals(DispositionCloseEffect.ShowToast("Berkas melebihi 2 MB"), effects.single())
    }

    @Test
    fun `an unsupported type and an unreadable file are refused`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onFilePicked(picked("a.docx", "application/msword"))
        vm.onFilePicked(PickedFile.Unreadable("b.pdf", "application/pdf"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.proofs.isEmpty())
        assertEquals(2, effects.size)
    }

    @Test
    fun `at most ten proofs and submit waits for a running upload`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onResultChange(DispositionResult.EXECUTED)
        vm.onNoteChange("Selesai")
        val effects = record(vm.effect)

        repeat(MAX_PROOFS + 1) { vm.onFilePicked(picked("f$it.pdf", "application/pdf")) }
        assertEquals(MAX_PROOFS, vm.uiState.value.proofs.size)
        assertTrue(vm.uiState.value.isUploading)

        vm.submit()
        assertEquals(setOf(CloseField.PROOFS), vm.uiState.value.errors.keys)
        advanceUntilIdle()

        assertTrue(repository.closed.isEmpty())
        assertNotNull(effects.firstOrNull { it is DispositionCloseEffect.ShowToast })
    }
}
