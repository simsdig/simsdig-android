package com.android.feature.attendance.ui.submission

import android.net.Uri
import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.FakeAttendanceRepository
import com.android.feature.attendance.FakeUploadRepository
import com.android.feature.attendance.TODAY
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.SubmitAttendanceStatusUseCase
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.settleUntil
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.teacherStatuses
import com.android.feature.attendance.util.AttendanceEvidenceUploader
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
 * Filing Izin, Sakit, Dinas Luar or Cuti (KB SG-A-12 rules 26 to 30, 77, 89) and withdrawing one
 * (rule 80). The server decides whether a submission stands; these pin what the form refuses to
 * send, what it sends, and how the reader is told.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceSubmissionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAttendanceRepository()
    private val uploadRepository = FakeUploadRepository()
    private val okHttpClient = mockk<OkHttpClient>()
    private val uploadedUrls = mutableListOf<String>()
    private var putStatus = 200

    /** Stands in for the JPEG re-encode, which needs a BitmapFactory the JVM does not have. */
    private var prepareEvidence: (ByteArray) -> ByteArray? = { it }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
        every { okHttpClient.newCall(any()) } answers {
            val request = firstArg<Request>()
            uploadedUrls += request.url.toString()
            mockk<Call> {
                every { execute() } returns Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(putStatus)
                    .message("OK")
                    .body("".toResponseBody(null))
                    .build()
            }
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun TestScope.started(): AttendanceSubmissionViewModel = AttendanceSubmissionViewModel(
        getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository),
        getAttendanceRecordsUseCase = GetAttendanceRecordsUseCase(repository),
        submitAttendanceStatusUseCase = SubmitAttendanceStatusUseCase(repository),
        cancelAttendanceSubmissionUseCase = CancelAttendanceSubmissionUseCase(repository),
        evidenceUploader = AttendanceEvidenceUploader(CreatePresignedUrlUseCase(uploadRepository), okHttpClient),
        prepareEvidence = { bytes -> prepareEvidence(bytes) }
    ).also { settle() }

    private fun List<AttendanceSubmissionEffect>.toasts() = filterIsInstance<AttendanceSubmissionEffect.ShowToast>()

    private fun TestScope.attachEvidence(vm: AttendanceSubmissionViewModel) {
        vm.onEvidenceSelected(mockk<Uri>(), ByteArray(32) { it.toByte() })
        settleUntil { vm.uiState.value.hasEvidence }
    }

    // ---- what is on offer ----

    @Test
    fun `the statuses on offer and today come from the config`() = runTest {
        repository.configAnswer = { Resource.Success(attendanceConfig(submittableStatuses = teacherStatuses())) }

        val state = started().uiState.value

        assertFalse(state.isLoading)
        assertEquals(
            listOf(AttendanceOutcome.EXCUSED, AttendanceOutcome.SICK, AttendanceOutcome.OFFICIAL_DUTY, AttendanceOutcome.LEAVE),
            state.statuses.map { it.status }
        )
        // Today is the school's, off the server's clock — not the phone's.
        assertEquals(TODAY, state.today)
    }

    @Test
    fun `a student is offered exactly what the server offered, and no more`() = runTest {
        // The default fixture is the student list: Izin and Sakit, never Dinas Luar or Cuti.
        val state = started().uiState.value

        assertEquals(listOf(AttendanceOutcome.EXCUSED, AttendanceOutcome.SICK), state.statuses.map { it.status })
    }

    /** iOS opens the sheet ready to send: the first status on offer, from today to today. */
    @Test
    fun `the form opens on the first status and today`() = runTest {
        val state = started().uiState.value

        assertEquals(AttendanceOutcome.EXCUSED, state.selectedStatus)
        assertEquals(TODAY, state.fromDate)
        assertEquals(TODAY, state.toDate)
        // No error greets the reader: the missing attachment is said once Kirim is tapped.
        assertNull(state.evidenceError)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `a PDF is kept as it was picked and staged as a PDF`() = runTest {
        val vm = started()
        val pdf = "%PDF-1.4".toByteArray()
        prepareEvidence = { error("A PDF is never re-encoded") }

        vm.onEvidenceSelected(mockk<Uri>(), pdf, "application/pdf")
        assertTrue(vm.uiState.value.isEvidencePdf)
        vm.submit()
        settleUntil { !vm.uiState.value.isSubmitting && repository.submitRequests.isNotEmpty() }

        val staged = uploadRepository.requests.single()
        assertEquals("application/pdf", staged.fileType)
        assertTrue(staged.fileName, staged.fileName.orEmpty().endsWith(".pdf"))
        assertEquals(pdf.size.toLong(), staged.fileSize)
    }

    @Test
    fun `a PDF over 10 MB is not taken`() = runTest {
        val vm = started()

        vm.onEvidenceSelected(mockk<Uri>(), ByteArray(10 * 1024 * 1024 + 1), "application/pdf")

        assertFalse(vm.uiState.value.hasEvidence)
        assertEquals("PDF terlalu besar. Maksimal 10 MB.", vm.uiState.value.evidenceError)
    }

    @Test
    fun `a config that fails to load is said in place, and a retry loads it`() = runTest {
        var fail = true
        repository.configAnswer = { if (fail) Resource.Error("Masalah koneksi internet") else Resource.Success(attendanceConfig()) }
        val vm = started()
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)

        fail = false
        vm.retry()
        settle()

        assertNull(vm.uiState.value.loadError)
        assertEquals(2, vm.uiState.value.statuses.size)
    }

    // ---- the reader's own upcoming filings ----

    @Test
    fun `upcoming filings are read from today across the whole reach of a submission, one page of 100`() = runTest {
        started()

        val query = repository.historyQueries.single()
        assertEquals(1, query.page)
        assertEquals(100, query.limit)
        assertEquals(TODAY, query.from)
        assertEquals("2026-11-01", query.to)
    }

    @Test
    fun `only the reader's own filings are listed, earliest first`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(
                    attendanceRecord(id = "a", date = "2026-08-03", outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF),
                    attendanceRecord(id = "b", date = "2026-08-02", outcome = AttendanceOutcome.DISPENSATION, statusSource = StatusSource.LETTER),
                    attendanceRecord(id = "c", date = "2026-08-01", outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF),
                    attendanceRecord(id = "d", date = TODAY, outcome = AttendanceOutcome.PRESENT, statusSource = StatusSource.TAP)
                )
            )
        }

        val upcoming = started().uiState.value.upcoming

        assertEquals(listOf("c", "a"), upcoming.map { it.id })
    }

    // ---- the form ----

    @Test
    fun `Izin collapses the range onto its single day`() = runTest {
        val vm = started()
        vm.selectStatus(AttendanceOutcome.EXCUSED)

        vm.onFromDateChanged("2026-08-04")

        assertEquals("2026-08-04", vm.uiState.value.fromDate)
        assertEquals("2026-08-04", vm.uiState.value.toDate)
        assertFalse(vm.uiState.value.allowsRange)
    }

    @Test
    fun `a date before today is not taken`() = runTest {
        // KB SG-A-12 rule 77: only the admin fills a date that has passed.
        val vm = started()
        vm.selectStatus(AttendanceOutcome.SICK)

        vm.onFromDateChanged("2026-07-30")

        // The form keeps the school's today it opened on.
        assertEquals("2026-07-31", vm.uiState.value.fromDate)
        assertTrue(vm.uiState.value.dateError!!.contains("sudah lewat"))
    }

    @Test
    fun `a range never runs backwards`() = runTest {
        val vm = started()
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-04")

        vm.onToDateChanged("2026-08-02")

        assertEquals("2026-08-04", vm.uiState.value.toDate)
        assertEquals("Tanggal selesai tidak boleh sebelum tanggal mulai.", vm.uiState.value.dateError)
    }

    @Test
    fun `a range longer than the server's 92 days is not taken`() = runTest {
        val vm = started()
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-03")

        // 2026-08-03 to 2026-11-02 is 92 days counting both ends; one more is refused (E-170053).
        vm.onToDateChanged("2026-11-02")
        assertEquals("2026-11-02", vm.uiState.value.toDate)
        assertNull(vm.uiState.value.dateError)

        vm.onToDateChanged("2026-11-03")
        assertEquals("2026-11-02", vm.uiState.value.toDate)
        assertEquals("Rentang pengajuan maksimal 92 hari.", vm.uiState.value.dateError)
    }

    @Test
    fun `a range stretched past 92 days by its start is refused before the photo is staged`() = runTest {
        val vm = started()
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-10")
        vm.onToDateChanged("2026-11-09")
        vm.onFromDateChanged("2026-08-03")
        attachEvidence(vm)

        vm.submit()
        settle()

        assertEquals("Rentang pengajuan maksimal 92 hari.", vm.uiState.value.dateError)
        assertTrue(uploadRepository.requests.isEmpty())
        assertTrue(repository.submitRequests.isEmpty())
    }

    @Test
    fun `the photo sent is the re-encoded one, and one that cannot be read is refused in place`() = runTest {
        val vm = started()
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-03")

        prepareEvidence = { null }
        vm.onEvidenceSelected(mockk<Uri>(), ByteArray(32))
        settleUntil { vm.uiState.value.evidenceError != null }
        assertFalse(vm.uiState.value.hasEvidence)
        assertFalse(vm.uiState.value.isPreparingEvidence)
        assertEquals("Foto tidak bisa dibaca. Pilih foto lain atau ambil dengan kamera.", vm.uiState.value.evidenceError)

        prepareEvidence = { ByteArray(7) }
        attachEvidence(vm)
        assertNull(vm.uiState.value.evidenceError)
        vm.submit()
        settleUntil { repository.submitRequests.isNotEmpty() }

        assertEquals(7L, uploadRepository.requests.single().fileSize)
    }

    @Test
    fun `a status that needs a photo is not sent without one`() = runTest {
        val vm = started()
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-03")

        vm.submit()
        settle()

        assertEquals("Lampiran wajib untuk Sakit.", vm.uiState.value.evidenceError)
        assertTrue(repository.submitRequests.isEmpty())
    }

    @Test
    fun `a range of Sakit with its photo is staged as an attendance upload and filed`() = runTest {
        repository.submitAnswer = { request ->
            Resource.Success(
                listOf("2026-08-03", "2026-08-04", "2026-08-05").map { day ->
                    attendanceRecord(id = day, date = day, outcome = request.status, statusSource = StatusSource.SELF)
                }
            )
        }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-03")
        vm.onToDateChanged("2026-08-05")
        vm.onNoteChanged("Demam, surat dokter terlampir")
        attachEvidence(vm)

        vm.submit()
        settleUntil { !vm.uiState.value.isSubmitting && repository.submitRequests.isNotEmpty() }

        assertEquals("ATTENDANCE", uploadRepository.requests.single().type)
        assertEquals(listOf("https://s3.test/upload"), uploadedUrls)
        val request = repository.submitRequests.single()
        assertEquals(AttendanceOutcome.SICK, request.status)
        assertEquals("2026-08-03", request.from)
        assertEquals("2026-08-05", request.to)
        assertEquals("temp/ATTENDANCE/photo.jpg", request.photoKey)
        assertEquals("Demam, surat dokter terlampir", request.note)

        val toast = effects.toasts().last()
        assertEquals(ToastType.SUCCESS, toast.type)
        assertTrue(toast.message, toast.message.startsWith("Sakit tercatat untuk 3 hari"))
        // The form is back to how it opened for the next one, and the list is read again.
        assertEquals(vm.uiState.value.statuses.first().status, vm.uiState.value.selectedStatus)
        assertEquals("2026-07-31", vm.uiState.value.fromDate)
        assertFalse(vm.uiState.value.hasEvidence)
        assertEquals(2, repository.historyQueries.size)
    }

    @Test
    fun `a status the policy asks no photo for is filed without one`() = runTest {
        // Cuti carries no photo by default (rule 89) — usually there is a letter behind it.
        repository.configAnswer = { Resource.Success(attendanceConfig(submittableStatuses = teacherStatuses())) }
        val vm = started()
        vm.selectStatus(AttendanceOutcome.LEAVE)
        vm.onFromDateChanged("2026-08-10")
        vm.onToDateChanged("2026-08-14")

        vm.submit()
        settleUntil { repository.submitRequests.isNotEmpty() }

        assertNull(repository.submitRequests.single().photoKey)
        assertTrue(uploadRepository.requests.isEmpty())
    }

    @Test
    fun `a refusal keeps the form and says why in the server's words`() = runTest {
        repository.submitAnswer = { Resource.Error("Batas izin berturut-turut sudah tercapai. (E-170054)") }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectStatus(AttendanceOutcome.EXCUSED)
        vm.onFromDateChanged("2026-08-03")
        attachEvidence(vm)

        vm.submit()
        settleUntil { repository.submitRequests.isNotEmpty() && !vm.uiState.value.isSubmitting }

        assertEquals("Batas izin berturut-turut sudah tercapai. (E-170054)", effects.toasts().last().message)
        assertEquals(ToastType.ERROR, effects.toasts().last().type)
        assertEquals(AttendanceOutcome.EXCUSED, vm.uiState.value.selectedStatus)
        assertTrue(vm.uiState.value.hasEvidence)
    }

    @Test
    fun `no connection is said plainly, and nothing is queued for later`() = runTest {
        uploadRepository.answer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-03")
        attachEvidence(vm)

        vm.submit()
        settleUntil { !vm.uiState.value.isSubmitting && effects.toasts().isNotEmpty() }

        assertTrue(repository.submitRequests.isEmpty())
        assertTrue(effects.toasts().last().message.startsWith("Tidak ada koneksi"))
    }

    @Test
    fun `storage that answers and refuses the photo is not reported as no connection`() = runTest {
        putStatus = 403
        val vm = started()
        val effects = record(vm.effect)
        vm.selectStatus(AttendanceOutcome.SICK)
        vm.onFromDateChanged("2026-08-03")
        attachEvidence(vm)

        vm.submit()
        settleUntil { !vm.uiState.value.isSubmitting && effects.toasts().isNotEmpty() }

        assertTrue(repository.submitRequests.isEmpty())
        assertEquals("Penyimpanan menolak foto bukti (HTTP 403)", vm.uiState.value.evidenceError)
        assertFalse(effects.toasts().last().message.startsWith("Tidak ada koneksi"))
    }

    @Test
    fun `a filed or withdrawn status tells the Presensi screen to read the day again`() = runTest {
        repository.configAnswer = { Resource.Success(attendanceConfig(submittableStatuses = teacherStatuses())) }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectStatus(AttendanceOutcome.LEAVE)
        vm.onFromDateChanged("2026-08-10")

        vm.submit()
        settleUntil { !vm.uiState.value.isSubmitting && repository.submitRequests.isNotEmpty() }
        assertEquals(1, effects.count { it == AttendanceSubmissionEffect.StatusChanged })

        vm.requestCancel("2026-08-10")
        vm.confirmCancel()
        settle()
        assertEquals(2, effects.count { it == AttendanceSubmissionEffect.StatusChanged })
    }

    // ---- withdrawing ----

    @Test
    fun `a withdrawal waits for a confirmation, then removes the day`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(attendanceRecord(id = "a", date = "2026-08-03", outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF))
            )
        }
        val vm = started()
        val effects = record(vm.effect)

        vm.requestCancel("2026-08-03")
        assertEquals("2026-08-03", vm.uiState.value.pendingCancelDate)
        assertTrue(repository.cancelledDates.isEmpty())

        repository.historyAnswer = { Resource.Success(emptyList()) }
        vm.confirmCancel()
        settle()

        assertEquals(listOf("2026-08-03"), repository.cancelledDates)
        assertTrue(vm.uiState.value.upcoming.isEmpty())
        assertNull(vm.uiState.value.pendingCancelDate)
        assertEquals(ToastType.SUCCESS, effects.toasts().last().type)
    }

    @Test
    fun `dismissing the confirmation withdraws nothing`() = runTest {
        val vm = started()

        vm.requestCancel("2026-08-03")
        vm.dismissCancel()
        settle()

        assertNull(vm.uiState.value.pendingCancelDate)
        assertTrue(repository.cancelledDates.isEmpty())
    }

    @Test
    fun `a withdrawal the server refuses leaves the day where it was`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(attendanceRecord(id = "a", date = "2026-08-03", outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF))
            )
        }
        repository.cancelAnswer = { Resource.Error("Tanggal sudah lewat. (E-170057)") }
        val vm = started()
        val effects = record(vm.effect)

        vm.requestCancel("2026-08-03")
        vm.confirmCancel()
        settle()

        assertEquals(listOf("a"), vm.uiState.value.upcoming.map { it.id })
        assertNull(vm.uiState.value.cancellingDate)
        assertEquals("Tanggal sudah lewat. (E-170057)", effects.toasts().last().message)
        assertFalse(effects.contains(AttendanceSubmissionEffect.StatusChanged))
    }

    @Test
    fun `a withdrawal that failed on the way back is settled by reading the list again`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(attendanceRecord(id = "a", date = "2026-08-03", outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF))
            )
        }
        // The DELETE landed, and its answer was lost on the way back.
        repository.cancelAnswer = { Resource.Error("Waktu permintaan habis") }
        val vm = started()

        vm.requestCancel("2026-08-03")
        repository.historyAnswer = { Resource.Success(emptyList()) }
        vm.confirmCancel()
        settle()

        assertEquals(listOf("2026-08-03"), repository.cancelledDates)
        assertTrue(vm.uiState.value.upcoming.isEmpty())
    }

    // ---- the words ----

    @Test
    fun `the confirmation counts the days the server filed, not the days asked for`() {
        // A range skips the days that owe nothing (rule 56), so "3 hari" is read off the answer.
        val written = listOf(
            attendanceRecord(date = "2026-09-24"),
            attendanceRecord(date = "2026-09-25"),
            attendanceRecord(date = "2026-09-28")
        )

        val message = AttendanceSubmissionViewModel.submittedMessage("Sakit", "2026-09-24", "2026-09-28", written)

        assertTrue(message, message.startsWith("Sakit tercatat untuk 3 hari"))
        assertEquals(
            "Izin tercatat untuk ${AttendanceSubmissionViewModel.displayDate("2026-09-24")}.",
            AttendanceSubmissionViewModel.submittedMessage("Izin", "2026-09-24", "2026-09-24", written.take(1))
        )
    }
}
