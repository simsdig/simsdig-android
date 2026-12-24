package com.android.feature.lms.ui.assignmentdetail

import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.LONG_PAST
import com.android.feature.lms.assignmentDetail
import com.android.feature.lms.attachment
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.domain.usecase.AddSubmissionFileUseCase
import com.android.feature.lms.domain.usecase.AddSubmissionLinkUseCase
import com.android.feature.lms.domain.usecase.CreateSubmissionDraftUseCase
import com.android.feature.lms.domain.usecase.GetAssignmentDetailUseCase
import com.android.feature.lms.domain.usecase.RemoveSubmissionAttachmentUseCase
import com.android.feature.lms.domain.usecase.SaveSubmissionTextUseCase
import com.android.feature.lms.domain.usecase.SubmitSubmissionUseCase
import com.android.feature.lms.domain.usecase.UnsubmitSubmissionUseCase
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.stubHtmlCompat
import com.android.feature.lms.submission
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The tugas editor: what it reads, when it writes, and the one rule it must never get backwards.
 *
 * The answer is autosaved on a 1,200 ms debounce rather than behind a save button, and the server
 * draft it saves into is created lazily — merely opening a tugas must issue no write at all. On the
 * way back in the server's copy normally wins, but never over edits the student has typed and not
 * yet saved: `syncedAnswer` starts null, so the *first* read always wins and only a later refresh
 * preserves typing. Inverted, that either erases work or freezes a stale draft on screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssignmentDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
        stubHtmlCompat()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- reading ----

    @Test
    fun `the tugas is read once even when the screen re-announces itself`() = runTest {
        val vm = viewModel()

        vm.load("assignment-1")
        vm.load("assignment-1")
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "getAssignmentDetail" })
    }

    @Test
    fun `the spinner is up while the first read is in flight and down after it`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("assignment-1", vm.uiState.value.assignment?.id)
    }

    @Test
    fun `a pull-to-refresh re-reads without blanking the screen`() = runTest {
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        vm.refresh()
        assertTrue("the indicator has to be up before the read returns", vm.uiState.value.isRefreshing)
        advanceUntilIdle()

        assertEquals(2, repository.calls.count { it == "getAssignmentDetail" })
        assertFalse(vm.uiState.value.isRefreshing)
        assertFalse("a refresh never shows the full-screen spinner", vm.uiState.value.isLoading)
    }

    @Test
    fun `a failed read is surfaced and retry asks again`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail()) }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals("assignment-1", vm.uiState.value.assignment?.id)
    }

    // ---- unavailable (SG-353) ----

    @Test
    fun `a 404 on the first read is unavailable, not a retryable error`() = runTest {
        repository.assignmentDetailAnswer = {
            Resource.Error(LmsErrors.ASSIGNMENT_UNAVAILABLE, code = LmsErrors.ASSIGNMENT_NOT_FOUND_CODE)
        }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isUnavailable)
        assertNull(state.assignment)
        assertFalse(state.isLoading)
        assertEquals(LmsErrors.ASSIGNMENT_UNAVAILABLE, state.error)
    }

    @Test
    fun `a refresh that meets the 404 clears the assignment that was on screen`() = runTest {
        val vm = loaded()
        repository.assignmentDetailAnswer = {
            Resource.Error(LmsErrors.ASSIGNMENT_UNAVAILABLE, code = LmsErrors.ASSIGNMENT_NOT_FOUND_CODE)
        }

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertNull(vm.uiState.value.assignment)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `an answer typed just before the 404 is not saved into a new draft`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail(submission = null)) }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()
        vm.onAnswerChange("Jawaban")
        repository.assignmentDetailAnswer = {
            Resource.Error(LmsErrors.ASSIGNMENT_UNAVAILABLE, code = LmsErrors.ASSIGNMENT_NOT_FOUND_CODE)
        }

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertEquals(0, repository.calls.count { it == "createSubmissionDraft" })
        assertEquals(0, repository.calls.count { it == "saveSubmissionText" })
    }

    @Test
    fun `any other failure is not unavailable`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Error("Terjadi kesalahan server") }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUnavailable)
        assertEquals("Terjadi kesalahan server", vm.uiState.value.error)
    }

    @Test
    fun `an assignment that opens again after being unavailable shows normally`() = runTest {
        repository.assignmentDetailAnswer = {
            Resource.Error(LmsErrors.ASSIGNMENT_UNAVAILABLE, code = LmsErrors.ASSIGNMENT_NOT_FOUND_CODE)
        }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()
        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail()) }

        vm.refresh()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUnavailable)
        assertEquals("assignment-1", vm.uiState.value.assignment?.id)
    }

    // ---- the lazy draft ----

    /**
     * The draft is created on the first real edit, never on open. A student who reads a tugas and
     * backs out must leave no DRAFT behind — that row is what turns "belum dikumpulkan" into
     * "sudah dikerjakan sebagian" on the teacher's roster.
     */
    @Test
    fun `opening a tugas and leaving without typing writes nothing at all`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail(submission = null)) }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()
        vm.back()
        advanceUntilIdle()

        assertEquals(listOf("getAssignmentDetail"), repository.calls)
    }

    @Test
    fun `the first edit is what creates the server-side draft`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail(submission = null)) }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        vm.onAnswerChange("Jawaban pertama")
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "createSubmissionDraft" })
        assertEquals(1, repository.calls.count { it == "saveSubmissionText" })
    }

    /** On a group assignment the draft the server returns can be a teammate's, started after the load. */
    @Test
    fun `a draft a teammate already started shows their answer when the student has typed nothing`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail(submission = null)) }
        repository.createDraftAnswer = {
            Resource.Success(submission(textContent = "Jawaban teman", attachments = listOf(attachment(id = "theirs"))))
        }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        vm.pickFile(PickedFile.Read("jawaban.jpg", "image/jpg", ByteArray(8)))
        advanceUntilIdle()

        assertEquals("Jawaban teman", vm.uiState.value.answerDraft)
        assertEquals(listOf("theirs", "attachment-1"), vm.uiState.value.attachments.map { it.id })
        assertEquals(
            "nothing was typed, so nothing is written over their text",
            0,
            repository.calls.count { it == "saveSubmissionText" },
        )
    }

    @Test
    fun `typing that created the draft is kept over a teammate's answer`() = runTest {
        repository.assignmentDetailAnswer = { Resource.Success(assignmentDetail(submission = null)) }
        repository.createDraftAnswer = { Resource.Success(submission(textContent = "Jawaban teman")) }
        val vm = viewModel()
        vm.load("assignment-1")
        advanceUntilIdle()

        vm.onAnswerChange("Jawaban saya")
        advanceUntilIdle()

        assertEquals("Jawaban saya", vm.uiState.value.answerDraft)
        assertEquals(1, repository.calls.count { it == "saveSubmissionText" })
    }

    // ---- the autosave debounce ----

    @Test
    fun `typing is not sent until the student stops for the debounce`() = runTest {
        val vm = loaded()

        vm.onAnswerChange("Jawa")
        advanceTimeBy(1_000)
        runCurrent()

        assertTrue("still typing — nothing may have gone out yet", repository.savedTexts.isEmpty())

        advanceUntilIdle()

        assertEquals(listOf("Jawa"), repository.savedTexts)
    }

    @Test
    fun `each keystroke restarts the countdown instead of queueing another save`() = runTest {
        val vm = loaded()

        vm.onAnswerChange("Jawa")
        advanceTimeBy(1_000)
        runCurrent()
        vm.onAnswerChange("Jawaban")
        advanceTimeBy(1_000)
        runCurrent()

        assertTrue(repository.savedTexts.isEmpty())

        advanceUntilIdle()

        assertEquals("only the final text is sent, once", listOf("Jawaban"), repository.savedTexts)
    }

    /** Leaving the screen must not leave work sitting in a pending timer. */
    @Test
    fun `flushing sends the pending answer straight away`() = runTest {
        val vm = loaded()

        vm.onAnswerChange("Jawaban")
        vm.flushAnswer()
        advanceUntilIdle()

        assertEquals(listOf("Jawaban"), repository.savedTexts)
    }

    @Test
    fun `an answer the server already holds is not saved again`() = runTest {
        val vm = loaded(assignmentDetail(submission = submission(status = SubmissionStatus.DRAFT, textContent = "Jawaban tersimpan")))

        assertEquals("Jawaban tersimpan", vm.uiState.value.answerDraft)

        vm.flushAnswer()
        advanceUntilIdle()

        assertTrue(repository.savedTexts.isEmpty())
    }

    @Test
    fun `a closed window stops the editor from writing at all`() = runTest {
        val vm = loaded(assignmentDetail(dueDate = LONG_PAST, submission = submission()))

        vm.onAnswerChange("Jawaban terlambat")
        vm.flushAnswer()
        advanceUntilIdle()

        assertEquals("the draft still shows what was typed", "Jawaban terlambat", vm.uiState.value.answerDraft)
        assertTrue("but nothing is sent past the deadline", repository.savedTexts.isEmpty())
    }

    @Test
    fun `a rejected save says so and leaves the draft where it is`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        repository.saveTextAnswer = { Resource.Error("Tugas tidak dapat diubah (saveText E-160003 400)") }

        vm.onAnswerChange("Jawaban")
        vm.flushAnswer()
        advanceUntilIdle()

        assertEquals("Jawaban", vm.uiState.value.answerDraft)
        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Tugas tidak dapat diubah (saveText E-160003 400)")),
            effects,
        )
        assertFalse("only a closed deadline locks the form", vm.uiState.value.isClosedByServer)
    }

    // ---- a backend older than SG-237 closes a returned submission at the deadline ----

    private val returnedPastDue = assignmentDetail(
        dueDate = LONG_PAST,
        submission = submission(status = SubmissionStatus.RETURNED),
    )

    private val deadlineClosed = "${LmsErrors.DEADLINE_CLOSED} (saveText E-160004 400)"

    /**
     * The app opens a returned submission past its deadline, as SG-237 allows. A school still on
     * the old rule answers every write with E-160004, so the first refusal locks the form and says
     * so once, rather than every autosave raising the same toast.
     */
    @Test
    fun `a save refused for a closed deadline locks the form and says so once`() = runTest {
        val vm = loaded(returnedPastDue)
        val effects = record(vm.effect)
        repository.saveTextAnswer = { Resource.Error(deadlineClosed) }

        vm.onAnswerChange("Jawaban")
        vm.flushAnswer()
        advanceUntilIdle()
        vm.onAnswerChange("Jawaban diperbaiki")
        vm.flushAnswer()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isClosedByServer)
        assertFalse(vm.uiState.value.isEditable)
        assertTrue(vm.uiState.value.isDeadlineLocked)
        assertEquals("the locked form sends nothing more", 1, repository.calls.count { it == "saveSubmissionText" })
        assertEquals(listOf(AssignmentDetailEffect.ShowToast(LmsErrors.DEADLINE_CLOSED)), effects)
    }

    @Test
    fun `an upload refused for a closed deadline locks the form`() = runTest {
        val vm = loaded(returnedPastDue)
        val effects = record(vm.effect)
        repository.addFileAnswer = { Resource.Error("${LmsErrors.DEADLINE_CLOSED} (attach/file E-160004 400)") }

        vm.pickFile(PickedFile.Read("jawaban.pdf", "image/jpg", ByteArray(8)))
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isEditable)
        assertTrue(vm.uiState.value.isDeadlineLocked)
        assertEquals(listOf(AssignmentDetailEffect.ShowToast(LmsErrors.DEADLINE_CLOSED)), effects)
    }

    @Test
    fun `a turn-in refused for a closed deadline locks the form instead of celebrating`() = runTest {
        val vm = loaded(returnedPastDue)
        val effects = record(vm.effect)
        // An older server still takes the PATCH here (it raced the deadline), then refuses the turn-in.
        repository.saveTextAnswer = { Resource.Success(submission(status = SubmissionStatus.RETURNED, textContent = it)) }
        repository.submitAnswer = { Resource.Error("${LmsErrors.DEADLINE_CLOSED} (submit E-160004 400)") }

        vm.onAnswerChange("Jawaban akhir")
        vm.submit()
        advanceUntilIdle()
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "submitSubmission" })
        assertFalse(vm.uiState.value.isSubmitting)
        assertTrue(vm.uiState.value.isDeadlineLocked)
        assertEquals(SubmissionStatus.RETURNED, vm.uiState.value.status)
        assertEquals(listOf(AssignmentDetailEffect.ShowToast(LmsErrors.DEADLINE_CLOSED)), effects)
    }

    // ---- who wins when a read lands on top of typing ----

    /** Nothing has been confirmed yet, so there is no "unsaved edit" to protect: the server wins. */
    @Test
    fun `the first read replaces whatever was already in the editor`() = runTest {
        repository.assignmentDetailAnswer = {
            Resource.Success(assignmentDetail(submission = submission(textContent = "Jawaban tersimpan")))
        }
        val vm = viewModel()

        vm.onAnswerChange("ketikan sebelum data datang")
        vm.load("assignment-1")
        advanceUntilIdle()

        assertEquals("Jawaban tersimpan", vm.uiState.value.answerDraft)
    }

    /** Once a read *has* landed, a later one must not overwrite what the student is still typing. */
    @Test
    fun `a refresh mid-sentence keeps the unsaved answer`() = runTest {
        val vm = loaded(assignmentDetail(submission = submission(status = SubmissionStatus.DRAFT, textContent = "Jawaban tersimpan")))

        vm.onAnswerChange("Jawaban tersimpan dan lanjutannya")
        vm.refresh()
        runCurrent()

        assertEquals("Jawaban tersimpan dan lanjutannya", vm.uiState.value.answerDraft)
        assertTrue("the refresh must not have raced the debounce", repository.savedTexts.isEmpty())
    }

    // ---- attachments ----

    @Test
    fun `an unsupported format is refused before anything is uploaded`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.pickFile(PickedFile.Read("tugas.exe", "application/x-msdownload", ByteArray(8)))
        advanceUntilIdle()

        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Format file tidak didukung. Unggah ${SubmissionFileType.LABEL}.")),
            effects,
        )
        assertTrue(repository.calls.none { it == "addSubmissionFile" })
    }

    @Test
    fun `an oversized file is refused before anything is uploaded`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.pickFile(PickedFile.Read("tugas.pdf", "application/pdf", OVERSIZED))
        advanceUntilIdle()

        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Ukuran file melebihi ${SubmissionFileType.MAX_SIZE_LABEL}.")),
            effects,
        )
        assertTrue(repository.calls.none { it == "addSubmissionFile" })
    }

    @Test
    fun `a file the reader stopped at the limit is refused on its size`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.pickFile(PickedFile.TooLarge("tugas.pdf", "application/pdf"))
        advanceUntilIdle()

        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Ukuran file melebihi ${SubmissionFileType.MAX_SIZE_LABEL}.")),
            effects,
        )
        assertTrue(repository.calls.none { it == "addSubmissionFile" })
    }

    @Test
    fun `a file that could not be read says so instead of crashing`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.pickFile(PickedFile.Unreadable("tugas.pdf", "application/pdf"))
        advanceUntilIdle()

        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi.")),
            effects,
        )
        assertTrue(repository.calls.none { it == "addSubmissionFile" })
    }

    @Test
    fun `an oversized file of the wrong type is still refused on its format`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.pickFile(PickedFile.TooLarge("tugas.exe", "application/x-msdownload"))
        advanceUntilIdle()

        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Format file tidak didukung. Unggah ${SubmissionFileType.LABEL}.")),
            effects,
        )
    }

    /** Type is checked first: an oversized `.exe` is named as the wrong format, not the wrong size. */
    @Test
    fun `a file that fails both gates is refused on its format`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.pickFile(PickedFile.Read("tugas.exe", "application/x-msdownload", OVERSIZED))
        advanceUntilIdle()

        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Format file tidak didukung. Unggah ${SubmissionFileType.LABEL}.")),
            effects,
        )
    }

    @Test
    fun `an accepted file is uploaded and joins the attachment list`() = runTest {
        val vm = loaded()

        vm.pickFile(PickedFile.Read("jawaban.pdf", "image/jpg", ByteArray(8)))
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "addSubmissionFile" })
        assertEquals(listOf("attachment-1"), vm.uiState.value.attachments.map { it.id })
        assertFalse(vm.uiState.value.isUploadingAttachment)
    }

    @Test
    fun `a file is sent with the server's type, not the one the phone reported`() = runTest {
        val vm = loaded()

        vm.pickFile(PickedFile.Read("tugas.docx", "application/octet-stream", ByteArray(8)))
        vm.pickFile(PickedFile.Read("nilai.csv", "text/comma-separated-values", ByteArray(8)))
        vm.pickFile(PickedFile.Read("tugas.pdf", null, ByteArray(8)))
        advanceUntilIdle()

        assertEquals(
            listOf(
                "tugas.docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "nilai.csv" to "text/csv",
                "tugas.pdf" to "application/pdf",
            ),
            repository.addedFiles.map { it.fileName to it.mimeType },
        )
    }

    /** The reader stops at the general limit, so a recording between the two arrives whole. */
    @Test
    fun `audio has its own, lower limit`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        val limit = SubmissionFileType.MAX_AUDIO_SIZE_BYTES.toInt()

        vm.pickFile(PickedFile.Read("rekaman.m4a", "audio/mpeg", ByteArray(limit + 1)))
        vm.pickFile(PickedFile.TooLarge("rekaman.mp3", "audio/mpeg"))
        advanceUntilIdle()
        assertEquals(List(2) { AssignmentDetailEffect.ShowToast("Ukuran audio melebihi 10MB.") }, effects)
        assertTrue(repository.addedFiles.isEmpty())

        vm.pickFile(PickedFile.Read("rekaman.m4a", "audio/mpeg", ByteArray(limit)))
        vm.pickFile(PickedFile.Read("video.mp4", "video/mp4", ByteArray(limit + 1)))
        advanceUntilIdle()
        assertEquals(listOf("audio/mp4", "video/mp4"), repository.addedFiles.map { it.mimeType })
    }

    @Test
    fun `a link is trimmed before it is sent`() = runTest {
        val vm = loaded()

        vm.addLink("   https://drive.test/berkas   ")
        advanceUntilIdle()

        assertTrue(repository.calls.contains("addSubmissionLink:https://drive.test/berkas"))
        assertEquals(listOf("attachment-link"), vm.uiState.value.attachments.map { it.id })
    }

    @Test
    fun `a scheme is required, whatever case it is typed in`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.addLink("HTTPS://drive.test/berkas")
        vm.addLink("drive.test/berkas")
        advanceUntilIdle()

        assertEquals(listOf("addSubmissionLink:HTTPS://drive.test/berkas"), repository.calls.filter { it.startsWith("addSubmissionLink") })
        assertEquals(listOf(AssignmentDetailEffect.ShowToast("Tautan harus diawali http:// atau https://")), effects)
    }

    /** The row stays visible but inert while the delete is in flight, and a second tap is ignored. */
    @Test
    fun `a delete already in flight is not sent twice`() = runTest {
        val vm = loaded(assignmentDetail(submission = submission(attachments = listOf(attachment()))))
        repository.writeGate = CompletableDeferred()

        vm.removeAttachment("attachment-1")
        runCurrent()

        assertEquals(setOf("attachment-1"), vm.uiState.value.removingAttachmentIds)

        vm.removeAttachment("attachment-1")
        runCurrent()
        repository.writeGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "removeSubmissionAttachment:attachment-1" })
        assertEquals(emptyList<Any>(), vm.uiState.value.attachments)
        assertEquals(emptySet<String>(), vm.uiState.value.removingAttachmentIds)
    }

    @Test
    fun `a delete the server refuses leaves the row on screen`() = runTest {
        val vm = loaded(assignmentDetail(submission = submission(attachments = listOf(attachment()))))
        val effects = record(vm.effect)
        repository.removeAttachmentAnswer = { Resource.Error("Gagal menghapus lampiran") }

        vm.removeAttachment("attachment-1")
        advanceUntilIdle()

        assertEquals(listOf("attachment-1"), vm.uiState.value.attachments.map { it.id })
        assertEquals(emptySet<String>(), vm.uiState.value.removingAttachmentIds)
        assertEquals(listOf(AssignmentDetailEffect.ShowToast("Gagal menghapus lampiran")), effects)
    }

    // ---- turning in and taking back ----

    /** Submitting grades whatever the server already holds, so the pending answer is flushed first. */
    @Test
    fun `a turn-in flushes the answer, submits, and celebrates`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onAnswerChange("Jawaban akhir")
        vm.submit()
        advanceUntilIdle()

        assertEquals(
            listOf("saveSubmissionText", "submitSubmission"),
            repository.calls.filter { it == "saveSubmissionText" || it == "submitSubmission" },
        )
        assertEquals(SubmissionStatus.SUBMITTED, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(listOf(AssignmentDetailEffect.Celebrate), effects)
    }

    @Test
    fun `a turn-in whose flush is rejected never reaches the submit call`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        repository.saveTextAnswer = { Resource.Error("Gagal menyimpan jawaban") }

        vm.onAnswerChange("Jawaban akhir")
        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.calls.none { it == "submitSubmission" })
        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(SubmissionStatus.DRAFT, vm.uiState.value.status)
        assertEquals(listOf(AssignmentDetailEffect.ShowToast("Gagal menyimpan jawaban")), effects)
    }

    @Test
    fun `an empty tugas is not submittable at all`() = runTest {
        val vm = loaded()

        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.calls.none { it == "submitSubmission" })
    }

    @Test
    fun `a withdrawal returns the work to a draft and says so`() = runTest {
        val vm = loaded(assignmentDetail(submission = submission(status = SubmissionStatus.SUBMITTED, submittedAt = "2026-08-20T09:00:00Z")))
        val effects = record(vm.effect)

        vm.unsubmit()
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "unsubmitSubmission" })
        assertEquals(SubmissionStatus.DRAFT, vm.uiState.value.status)
        assertEquals(
            listOf(AssignmentDetailEffect.ShowToast("Pengumpulan dibatalkan. Kamu bisa mengubah jawaban.")),
            effects,
        )
    }

    @Test
    fun `a graded submission cannot be withdrawn`() = runTest {
        val vm = loaded(assignmentDetail(submission = submission(status = SubmissionStatus.GRADED, grade = 90.0)))

        vm.unsubmit()
        advanceUntilIdle()

        assertTrue(repository.calls.none { it == "unsubmitSubmission" })
    }

    @Test
    fun `the back intent leaves the screen`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.back()
        advanceUntilIdle()

        assertEquals(listOf(AssignmentDetailEffect.NavigateBack), effects)
    }

    // ---- harness ----

    private fun viewModel() = AssignmentDetailViewModel(
        GetAssignmentDetailUseCase(repository),
        CreateSubmissionDraftUseCase(repository),
        SaveSubmissionTextUseCase(repository),
        AddSubmissionFileUseCase(repository),
        AddSubmissionLinkUseCase(repository),
        RemoveSubmissionAttachmentUseCase(repository),
        SubmitSubmissionUseCase(repository),
        UnsubmitSubmissionUseCase(repository),
    )

    /**
     * A ViewModel with the tugas already on screen, so a test can start at the interesting part.
     * The load's own traffic is cleared afterwards — every assertion below is about what the *edit*
     * did, not about the read that set it up.
     */
    private fun TestScope.loaded(detail: AssignmentDetail = assignmentDetail(submission = submission())): AssignmentDetailViewModel {
        repository.assignmentDetailAnswer = { Resource.Success(detail) }
        return viewModel().also {
            it.load("assignment-1")
            advanceUntilIdle()
            repository.calls.clear()
            repository.savedTexts.clear()
        }
    }

    private companion object {
        /** One byte past `maxSizeByType.SUBMISSION`. Built once per class — it is 20 MB. */
        val OVERSIZED = ByteArray((SubmissionFileType.MAX_SIZE_BYTES + 1).toInt())
    }
}
