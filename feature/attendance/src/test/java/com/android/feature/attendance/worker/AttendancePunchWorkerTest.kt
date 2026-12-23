package com.android.feature.attendance.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.attendance.FakeAttendanceRepository
import com.android.feature.attendance.FakeUploadRepository
import com.android.feature.attendance.InMemoryPreferences
import com.android.feature.attendance.USER_ID
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.data.local.AttendanceEvidenceStore
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.pendingPunch
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DeviceClock
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * The replay of a punch queued offline (KB SG-A-12 rule 86): sent as an offline punch with the time
 * it was tapped, marked suspicious when the phone clock moved while it waited, and — when the server
 * still refuses it — handed to the failure store and the tray exactly as before.
 */
class AttendancePunchWorkerTest {

    private val preferences = InMemoryPreferences()
    private val repository = FakeAttendanceRepository()
    private val uploads = FakeUploadRepository()
    private val photoFileStore = mockk<AttendancePhotoFileStore>(relaxed = true)
    private val queue = AttendanceOfflineQueueStore(preferences) { USER_ID }
    private val evidence = AttendanceEvidenceStore(preferences, photoFileStore) { USER_ID }
    private val failures = AttendanceFailedPunchStore(preferences, photoFileStore) { USER_ID }
    private val notifier = mockk<AttendancePunchNotifier>(relaxed = true)
    private val deviceClock = mockk<DeviceClock>()

    /** The moment of the tap: 07:55 WITA on 31 July. */
    private val tap = ClockReading(wallMillis = 1_785_455_700_000L, elapsedMillis = 40_000_000L, bootCount = 7)

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    private val scheduler = mockk<AttendanceOfflineScheduler>(relaxed = true)

    private fun worker(runAttemptCount: Int = 0) = AttendancePunchWorker(
        context = mockk<Context>(relaxed = true),
        params = mockk<WorkerParameters>(relaxed = true) { every { this@mockk.runAttemptCount } returns runAttemptCount },
        queueStore = queue,
        attendanceRepository = repository,
        createPresignedUrlUseCase = CreatePresignedUrlUseCase(uploads),
        photoFileStore = photoFileStore,
        evidenceStore = evidence,
        failedPunchStore = failures,
        notifier = notifier,
        uploadOkHttpClient = mockk<OkHttpClient>(),
        deviceClock = deviceClock,
        scheduler = scheduler
    )

    /** The clock twenty minutes on, with both clocks having moved together. */
    private fun honestLater() = ClockReading(
        wallMillis = tap.wallMillis + 20 * 60_000L,
        elapsedMillis = tap.elapsedMillis + 20 * 60_000L,
        bootCount = 7
    )

    /** An honest phone at [instant], on the same boot as [tap]. */
    private fun clockAt(instant: String): ClockReading {
        val wallMillis = Instant.parse(instant).toEpochMilli()
        return ClockReading(wallMillis, tap.elapsedMillis + (wallMillis - tap.wallMillis), bootCount = 7)
    }

    /** 15:35 WITA, the same day as [tap]. */
    private val checkOutTap = clockAt("2026-07-31T07:35:00Z")

    /** Answers a check-out the way Core does: refused for good until a check-in is stored. */
    private fun answerCheckOutOnlyAfterCheckIn(checkInAnswer: () -> Resource<AttendanceRecord>) {
        var isCheckedIn = false
        repository.checkInAnswer = { checkInAnswer().also { if (it is Resource.Success) isCheckedIn = true } }
        repository.checkOutAnswer = {
            if (isCheckedIn) {
                Resource.Success(attendanceRecord(checkOutAt = "2026-07-31T07:35:00Z"))
            } else {
                Resource.Error("Anda belum melakukan presensi masuk (E-170025)", isRefused = true, code = "E-170025")
            }
        }
    }

    private suspend fun queuedIds() = queue.getAll().map { it.clientRequestId }

    @Test
    fun `a queued punch replays as an offline punch at the time it was tapped`() = runTest {
        every { deviceClock.read() } returns honestLater()
        queue.add(pendingPunch("queued-1", queuedAtEpochMillis = tap.wallMillis + 30_000L, tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        val request = repository.checkInRequests.single()
        assertEquals("queued-1", request.clientRequestId)
        assertTrue(request.isOffline)
        assertEquals("2026-07-30T23:55:00Z", request.occurredAt)
        assertFalse(request.isClockChanged)
        assertTrue(queue.getAll().isEmpty())
    }

    @Test
    fun `a punch whose phone clock moved while it waited replays as suspicious`() = runTest {
        // Tapped with the clock set back, then put right before the network returned.
        every { deviceClock.read() } returns ClockReading(
            wallMillis = tap.wallMillis + 70 * 60_000L,
            elapsedMillis = tap.elapsedMillis + 10 * 60_000L,
            bootCount = 7
        )
        queue.add(pendingPunch("queued-1", tap = tap))

        worker().doWork()

        assertTrue(repository.checkInRequests.single().isClockChanged)
    }

    @Test
    fun `a punch flagged while it waited stays suspicious even after the clock was put back`() = runTest {
        every { deviceClock.read() } returns honestLater()
        queue.add(pendingPunch("queued-1", tap = tap, isClockChanged = true))

        worker().doWork()

        assertTrue(repository.checkInRequests.single().isClockChanged)
    }

    @Test
    fun `a departure replays through the check-out route with the same markers`() = runTest {
        every { deviceClock.read() } returns honestLater()
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = tap))

        worker().doWork()

        assertTrue(repository.checkInRequests.isEmpty())
        assertTrue(repository.checkOutRequests.single().isOffline)
    }

    @Test
    fun `a replay the server refuses still reaches the failure store and the tray`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = {
            Resource.Error("Hari presensi sudah berakhir. (E-170080)", isRefused = true, code = "E-170080")
        }
        queue.add(pendingPunch("queued-1", tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(queue.getAll().isEmpty())
        val failure = failures.getAll().single()
        assertEquals("queued-1", failure.clientRequestId)
        assertEquals("Hari presensi sudah berakhir. (E-170080)", failure.message)
        assertEquals(tap.wallMillis, failure.tappedAtEpochMillis)
        verify { notifier.notifyFailure(failure) }
    }

    @Test
    fun `a departure queued while the arrival is being sent goes out in the same run`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = {
            runBlocking { queue.add(pendingPunch("queued-out", isCheckIn = false, tap = tap)) }
            Resource.Success(attendanceRecord(date = "2026-07-31"))
        }
        queue.add(pendingPunch("queued-in", tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals("queued-out", repository.checkOutRequests.single().clientRequestId)
        assertTrue(queue.getAll().isEmpty())
    }

    @Test
    fun `a replay that keeps finding no network stops growing its wait and comes back in fifteen minutes`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        queue.add(pendingPunch("queued-1", tap = tap))

        val result = worker(runAttemptCount = AttendanceOfflineScheduler.MAX_BACKOFF_ATTEMPTS).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(listOf("queued-1"), queue.getAll().map { it.clientRequestId })
        verify { scheduler.scheduleCappedRetry() }
    }

    @Test
    fun `a replay that still finds no network stays queued for the next attempt`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        queue.add(pendingPunch("queued-1", tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(listOf("queued-1"), queue.getAll().map { it.clientRequestId })
    }

    @Test
    fun `a delivered punch files its evidence under the day the server named`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = { Resource.Success(attendanceRecord(date = "2026-07-31")) }
        queue.add(pendingPunch("queued-1", tap = tap))

        worker().doWork()

        val filed = evidence.getForDate("2026-07-31").single()
        assertTrue(filed.isCheckIn)
        assertEquals(tap.wallMillis, filed.recordedAtEpochMillis)
    }

    @Test
    fun `a replay that meets a server failure stays queued with its tap time`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = { Resource.Error("Terjadi kesalahan: 503") }
        queue.add(pendingPunch("queued-1", tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(tap.wallMillis, queue.getAll().single().tapWallMillis)
        assertTrue(failures.getAll().isEmpty())
        verify(exactly = 0) { notifier.notifyFailure(any()) }
    }

    @Test
    fun `a replay sent on a dead session stays queued for the next sign-in`() = runTest {
        every { deviceClock.read() } returns honestLater()
        repository.checkInAnswer = {
            Resource.Error("Sesi telah berakhir", isUnauthorized = true, isRefused = true)
        }
        queue.add(pendingPunch("queued-1", tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(listOf("queued-1"), queue.getAll().map { it.clientRequestId })
        assertTrue(failures.getAll().isEmpty())
    }

    @Test
    fun `a departure waits for an arrival the server could not take yet and then goes out at its own time`() = runTest {
        every { deviceClock.read() } returns clockAt("2026-07-31T07:45:00Z")
        val temporaryFailures = listOf<Resource<AttendanceRecord>>(
            Resource.Error("Terjadi kesalahan: 503"),
            Resource.Error("Masalah koneksi internet", isOffline = true)
        )
        var answer: Resource<AttendanceRecord> = temporaryFailures.first()
        answerCheckOutOnlyAfterCheckIn { answer }
        queue.add(pendingPunch("queued-in", tap = tap))
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = checkOutTap))

        temporaryFailures.forEach { failure ->
            answer = failure
            assertEquals(ListenableWorker.Result.retry(), worker().doWork())
            assertTrue(repository.checkOutRequests.isEmpty())
            assertEquals(listOf("queued-in", "queued-out"), queuedIds())
        }

        answer = Resource.Success(attendanceRecord(date = "2026-07-31"))
        assertEquals(ListenableWorker.Result.success(), worker().doWork())

        assertEquals("2026-07-31T07:35:00Z", repository.checkOutRequests.single().occurredAt)
        assertTrue(queuedIds().isEmpty())
        assertTrue(failures.getAll().isEmpty())
    }

    @Test
    fun `a departure waits for an arrival whose photo cannot be uploaded yet`() = runTest {
        every { deviceClock.read() } returns clockAt("2026-07-31T07:45:00Z")
        val photo = File.createTempFile("arrival", ".jpg").apply {
            deleteOnExit()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        uploads.answer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        answerCheckOutOnlyAfterCheckIn { Resource.Success(attendanceRecord(date = "2026-07-31")) }
        queue.add(pendingPunch("queued-in", localPhotoFilePath = photo.absolutePath, tap = tap))
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = checkOutTap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertTrue(repository.checkInRequests.isEmpty())
        assertTrue(repository.checkOutRequests.isEmpty())
        assertEquals(listOf("queued-in", "queued-out"), queuedIds())
    }

    @Test
    fun `a departure queued while the arrival is failing waits too`() = runTest {
        every { deviceClock.read() } returns clockAt("2026-07-31T07:45:00Z")
        answerCheckOutOnlyAfterCheckIn {
            runBlocking { queue.add(pendingPunch("queued-out", isCheckIn = false, tap = checkOutTap)) }
            Resource.Error("Terjadi kesalahan: 503")
        }
        queue.add(pendingPunch("queued-in", tap = tap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertTrue(repository.checkOutRequests.isEmpty())
        assertEquals(listOf("queued-in", "queued-out"), queuedIds())
    }

    @Test
    fun `the day a departure waits in is the school's own, not the fallback zone's`() = runTest {
        // 05:30 and 23:30 WIB: one day in the school, two in WITA.
        every { deviceClock.read() } returns clockAt("2026-07-31T16:40:00Z")
        repository.savedConfig = SavedAttendanceConfig(attendanceConfig(timeZone = "Asia/Jakarta"), receivedAt = tap)
        answerCheckOutOnlyAfterCheckIn { Resource.Error("Terjadi kesalahan: 503") }
        queue.add(pendingPunch("queued-in", tap = clockAt("2026-07-30T22:30:00Z")))
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = clockAt("2026-07-31T16:30:00Z")))

        worker().doWork()

        assertTrue(repository.checkOutRequests.isEmpty())
        assertEquals(listOf("queued-in", "queued-out"), queuedIds())
    }

    @Test
    fun `an arrival the server refuses for good does not keep the departure waiting`() = runTest {
        every { deviceClock.read() } returns clockAt("2026-07-31T07:45:00Z")
        answerCheckOutOnlyAfterCheckIn {
            Resource.Error("Waktu presensi sudah berakhir (E-170024)", isRefused = true, code = "E-170024")
        }
        queue.add(pendingPunch("queued-in", tap = tap))
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = checkOutTap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(queuedIds().isEmpty())
        assertEquals(listOf("queued-in", "queued-out"), failures.getAll().map { it.clientRequestId })
    }

    @Test
    fun `a waiting arrival of another day or slot does not hold a departure back`() = runTest {
        every { deviceClock.read() } returns clockAt("2026-07-31T07:45:00Z")
        repository.checkInAnswer = { Resource.Error("Terjadi kesalahan: 503") }
        queue.add(pendingPunch("yesterday-in", tap = clockAt("2026-07-30T07:35:00Z")))
        queue.add(pendingPunch("other-slot-in", slotId = "slot-2", tap = tap))
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = checkOutTap))

        val result = worker().doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals("queued-out", repository.checkOutRequests.single().clientRequestId)
        assertEquals(listOf("yesterday-in", "other-slot-in"), queuedIds())
    }

    @Test
    fun `a departure stops waiting once its day is over and the refusal is explained`() = runTest {
        // 00:05 WITA the next day, with the arrival still not taken.
        every { deviceClock.read() } returns clockAt("2026-07-31T16:05:00Z")
        repository.checkInAnswer = { Resource.Error("Terjadi kesalahan: 503") }
        repository.checkOutAnswer = {
            Resource.Error("Hari presensi sudah berakhir. (E-170080)", isRefused = true, code = "E-170080")
        }
        queue.add(pendingPunch("queued-in", tap = tap))
        queue.add(pendingPunch("queued-out", isCheckIn = false, tap = checkOutTap))

        worker().doWork()

        assertEquals(listOf("queued-in"), queuedIds())
        val failure = failures.getAll().single()
        assertEquals("queued-out", failure.clientRequestId)
        verify { notifier.notifyFailure(failure) }
    }
}
