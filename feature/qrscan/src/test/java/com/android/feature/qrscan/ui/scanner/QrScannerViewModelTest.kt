package com.android.feature.qrscan.ui.scanner

import com.android.feature.qrscan.domain.model.QrScanOutcome
import com.android.feature.qrscan.domain.model.QrScanRefusal
import com.android.feature.qrscan.domain.model.QrScanResult
import com.android.feature.qrscan.domain.repository.QrScanRepository
import com.android.feature.qrscan.domain.usecase.ScanQrUseCase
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QrScannerViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = RecordingRepository()
    private var clock = 1_000_000L

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = QrScannerViewModel(ScanQrUseCase(repository), now = { clock })

    @Test
    fun `posts the decoded string verbatim`() = runTest {
        repository.enqueue(resolved())
        val vm = viewModel()

        vm.onQrCodeDetected("CR1:ca:ses_1:481920")
        advanceUntilIdle()

        assertEquals(listOf("CR1:ca:ses_1:481920"), repository.posted)
    }

    @Test
    fun `a code held in frame is posted once, not once per camera frame`() = runTest {
        repository.enqueue(resolved())
        val vm = viewModel()

        repeat(12) { vm.onQrCodeDetected("CR1:ca:ses_1:481920") }
        advanceUntilIdle()

        assertEquals(1, repository.posted.size)
    }

    @Test
    fun `a stale code leaves the camera scanning, and the next rotation succeeds`() = runTest {
        repository.enqueue(refused(recoverable = true, message = "Kode sudah berganti."))
        repository.enqueue(resolved())
        val vm = viewModel()

        vm.onQrCodeDetected("CR1:ca:ses_1:000001")
        advanceUntilIdle()

        assertFalse("a stale code must not stop scanning", vm.uiState.value.isPaused)
        assertNull(vm.uiState.value.outcome)

        vm.onQrCodeDetected("CR1:ca:ses_1:000002")
        advanceUntilIdle()

        assertEquals(2, repository.posted.size)
        assertTrue(vm.uiState.value.outcome is QrScannerOutcome.Resolved)
    }

    @Test
    fun `a blocking refusal stops scanning until it is acknowledged`() = runTest {
        repository.enqueue(refused(recoverable = false, message = "Sesi sudah ditutup."))
        val vm = viewModel()

        vm.onQrCodeDetected("CR1:ca:ses_1:000001")
        advanceUntilIdle()

        val outcome = vm.uiState.value.outcome
        assertTrue(outcome is QrScannerOutcome.Blocked)
        assertTrue(vm.uiState.value.isPaused)

        vm.onQrCodeDetected("CR1:ca:ses_1:000002")
        advanceUntilIdle()
        assertEquals("nothing may be posted while a result is up", 1, repository.posted.size)

        vm.dismissOutcome()
        assertNull(vm.uiState.value.outcome)
        assertFalse(vm.uiState.value.isPaused)
    }

    @Test
    fun `a type this build cannot render is a result, not a failure`() = runTest {
        repository.enqueue(QrScanOutcome.Resolved(QrScanResult.Unsupported("library-loan")))
        val vm = viewModel()

        vm.onQrCodeDetected("CR1:ll:lib_1:123456")
        advanceUntilIdle()

        val outcome = vm.uiState.value.outcome
        assertTrue(outcome is QrScannerOutcome.Resolved)
        assertEquals(
            QrScanResult.Unsupported("library-loan"),
            (outcome as QrScannerOutcome.Resolved).result
        )
    }

    @Test
    fun `a failure that never reached the server lets the same code be retried`() = runTest {
        repository.enqueue(refused(recoverable = true, message = "Tidak ada koneksi.", code = null))
        repository.enqueue(resolved())
        val vm = viewModel()

        vm.onQrCodeDetected("CR1:ca:ses_1:000001")
        advanceUntilIdle()

        vm.onQrCodeDetected("CR1:ca:ses_1:000001")
        advanceUntilIdle()

        assertEquals("the same payload deserves another go after a network drop", 2, repository.posted.size)
    }

    @Test
    fun `scanning is held back before the server's per-minute ceiling is hit`() = runTest {
        val vm = viewModel()

        repeat(9) { index ->
            repository.enqueue(refused(recoverable = true, message = "Kode sudah berganti."))
            vm.onQrCodeDetected("CR1:ca:ses_1:00000$index")
            advanceUntilIdle()
        }

        // The next one is held by the client, before the server would have to refuse it — hitting
        // the real limit costs a full minute of refusals.
        vm.onQrCodeDetected("CR1:ca:ses_1:999998")

        assertEquals("must stop short of the server's 10 per minute", 9, repository.posted.size)
        assertNotNull(vm.uiState.value.hint)
        assertTrue(vm.uiState.value.cooldownSeconds > 0)
        advanceUntilIdle()

        // A minute later the window has rolled over and scanning resumes on its own.
        clock += 61_000
        repository.enqueue(resolved())
        vm.onQrCodeDetected("CR1:ca:ses_1:999999")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.outcome is QrScannerOutcome.Resolved)
    }

    private fun resolved() = QrScanOutcome.Resolved(
        QrScanResult.CourseAttendance(
            type = "ca",
            attendanceId = "att_1",
            sessionId = "ses_1",
            courseId = "crs_1",
            courseTitle = "Matematika X-1",
            date = null,
            status = com.android.feature.qrscan.domain.model.CourseAttendanceStatus.PRESENT,
        )
    )

    private fun refused(
        recoverable: Boolean,
        message: String,
        code: String? = "CR-520006",
    ) = QrScanOutcome.Refused(
        QrScanRefusal(code = code, message = message, recoverable = recoverable)
    )

    private class RecordingRepository : QrScanRepository {
        val posted = mutableListOf<String>()
        private val queued = ArrayDeque<QrScanOutcome>()

        fun enqueue(outcome: QrScanOutcome) = queued.addLast(outcome)

        override suspend fun scan(payload: String): QrScanOutcome {
            posted += payload
            return queued.removeFirstOrNull()
                ?: QrScanOutcome.Refused(
                    QrScanRefusal(code = null, message = "unexpected call", recoverable = true)
                )
        }
    }
}
