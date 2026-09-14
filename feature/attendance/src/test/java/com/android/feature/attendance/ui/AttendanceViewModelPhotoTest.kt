package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.common.Resource
import com.android.core.common.upload.Presigned
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.failedPunch
import com.android.feature.attendance.outsideZone
import com.android.feature.attendance.pendingPunch
import com.android.feature.attendance.punchEvidence
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.settleUntil
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.studentReasons
import com.android.feature.attendance.domain.model.PhotoPolicy
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * The selfie: the durable copy that makes an offline capture worth something, the two very
 * different ways staging it can fail, and the sweep that must never delete a file somebody still
 * owns.
 *
 * The bytes handed in here are small, so `AttendancePhoto.prepareForUpload` returns them untouched
 * without ever reaching `BitmapFactory` — the re-encode path belongs to the framework wrapper, not
 * to this ViewModel.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelPhotoTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = AttendanceViewModelHarness()

    /** A real file, because `retryPendingPhotoUpload` reads the bytes back off disk. */
    private lateinit var photoFile: File

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
        photoFile = File.createTempFile("attendance-photo", ".jpg")
        photoFile.writeBytes(ByteArray(64) { it.toByte() })
        harness.savedPhotoPath = photoFile.absolutePath
    }

    @After
    fun tearDown() {
        photoFile.delete()
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun TestScope.started(): AttendanceViewModel = harness.build().also {
        settle()
        it.onLocationPermissionGranted()
        settle()
    }

    /** Runs a capture all the way through, across the two `Dispatchers.IO` hops it makes. */
    private fun TestScope.capture(vm: AttendanceViewModel) {
        vm.onPhotoCaptured(mockk<Uri>())
        vm.onPhotoReadyForUpload(ByteArray(64) { it.toByte() }, "selfie.jpg")
        settle()
        settleUntil { !vm.uiState.value.isUploadingPhoto }
        settle()
    }

    private fun List<AttendanceEffect>.toasts() = filterIsInstance<AttendanceEffect.ShowToast>()

    // ---- staging the photo ----

    @Test
    fun `a staged photo hands the punch its key`() = harness.attendanceTest {
        val vm = started()
        val effects = record(vm.effect)

        capture(vm)

        assertEquals("temp/ATTENDANCE/photo.jpg", vm.uiState.value.uploadedPhotoKey)
        assertEquals(listOf("https://s3.test/upload"), harness.uploadedUrls)
        assertEquals("Foto berhasil diupload", effects.toasts().last().message)
        assertEquals(ToastType.SUCCESS, effects.toasts().last().type)

        vm.clockIn()
        settle()
        assertEquals("temp/ATTENDANCE/photo.jpg", harness.repository.checkInRequests.single().photoKey)
    }

    /**
     * Written before anything else touches the bytes, connectivity or not: a presigned key stages
     * for only ~24h and the file does not expire, so the offline queue's source of truth is the file.
     */
    @Test
    fun `the durable copy is written even when the presign never happens`() = harness.attendanceTest {
        harness.uploadRepository.answer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = started()
        val effects = record(vm.effect)

        capture(vm)

        verify { harness.photoFileStore.save(any()) }
        assertEquals(photoFile.absolutePath, vm.uiState.value.localPhotoFilePath)
        assertNull(vm.uiState.value.uploadedPhotoKey)
        val toast = effects.toasts().last()
        assertEquals("Foto tersimpan, akan diunggah otomatis saat online", toast.message)
        assertEquals(ToastType.WARNING, toast.type)
    }

    /**
     * A refusal is not recoverable and used to wear the same reassuring wording: the reader was told
     * the photo was safe, then the punch was refused for missing evidence with no way to connect the
     * two.
     */
    @Test
    fun `a refused presign reads as an error, not as a photo safely put away`() = harness.attendanceTest {
        harness.uploadRepository.answer = { Resource.Error("Tipe file tidak didukung. (E-140003)") }
        val vm = started()
        val effects = record(vm.effect)

        capture(vm)

        val toast = effects.toasts().last()
        assertEquals("Tipe file tidak didukung. (E-140003)", toast.message)
        assertEquals(ToastType.ERROR, toast.type)
    }

    /** The PUT itself failing is the same recoverable story as an unreachable presign. */
    @Test
    fun `a PUT that does not land leaves the photo staged locally`() = harness.attendanceTest {
        harness.uploadSucceeds = false
        val vm = started()
        val effects = record(vm.effect)

        capture(vm)

        assertNull(vm.uiState.value.uploadedPhotoKey)
        assertEquals(photoFile.absolutePath, vm.uiState.value.localPhotoFilePath)
        assertEquals("Foto tersimpan, akan diunggah otomatis saat online", effects.toasts().last().message)
    }

    /** The punch wants the raw S3 key, never a URL — unlike every other upload flow in this app. */
    @Test
    fun `a presign that answers without a key is treated as a failed staging`() = harness.attendanceTest {
        harness.uploadRepository.answer = { Resource.Success(Presigned(uploadUrl = "https://s3.test/upload", key = null)) }
        val vm = started()
        val effects = record(vm.effect)

        capture(vm)

        assertNull(vm.uiState.value.uploadedPhotoKey)
        assertTrue(harness.uploadedUrls.isEmpty())
        assertEquals("Foto tersimpan, akan diunggah otomatis saat online", effects.toasts().last().message)
    }

    // ---- the retry submitPunch makes on the way out ----

    /**
     * A photo captured offline never got a key. If connectivity is back by the time the reader
     * actually taps submit, the fast path still wins — one more attempt, and the key goes with the
     * punch.
     */
    @Test
    fun `a photo that missed its first staging is retried at submit time`() = harness.attendanceTest {
        var offline = true
        harness.uploadRepository.answer = {
            if (offline) Resource.Error("Masalah koneksi internet", isOffline = true)
            else Resource.Success(Presigned(uploadUrl = "https://s3.test/retry", key = "temp/ATTENDANCE/retried.jpg"))
        }
        val vm = started()
        capture(vm)
        assertNull(vm.uiState.value.uploadedPhotoKey)

        offline = false
        vm.clockIn()
        settleUntil { harness.repository.checkInRequests.isNotEmpty() }
        settle()

        assertEquals("temp/ATTENDANCE/retried.jpg", harness.repository.checkInRequests.single().photoKey)
    }

    /**
     * Merely unreachable is exactly what the queue exists for: the punch goes to it, carrying the
     * file rather than a key, and the worker re-presigns both at replay time.
     */
    @Test
    fun `an unreachable server queues the punch with the file, not with a key`() = harness.attendanceTest {
        harness.uploadRepository.answer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        harness.repository.checkInAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = started()
        capture(vm)

        vm.clockIn()
        settle()

        val queued = harness.offlineQueueStore.getAll().single()
        assertEquals(photoFile.absolutePath, queued.localPhotoFilePath)
        assertNull(harness.repository.checkInRequests.single().photoKey)
        assertNull(vm.uiState.value.localPhotoFilePath)
    }

    /**
     * A refusal will be refused identically on replay, so a punch that owes the server evidence is
     * neither sent nor queued — both would only reproduce it, on a screen that had already accepted
     * the photo.
     */
    @Test
    fun `a punch that owes evidence is neither sent nor queued when the photo was refused`() = harness.attendanceTest {
        harness.repository.configAnswer = {
            Resource.Success(attendanceConfig(slots = listOf(attendanceSlot(photoPolicy = PhotoPolicy.REQUIRED))))
        }
        harness.uploadRepository.answer = { Resource.Error("Tipe file tidak didukung. (E-140003)") }
        val vm = started()
        capture(vm)
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        val toast = effects.toasts().last()
        assertEquals(
            "Presensi ini wajib berfoto, tapi fotonya gagal diunggah: Tipe file tidak didukung. (E-140003)",
            toast.message
        )
        assertEquals(ToastType.ERROR, toast.type)
        assertTrue(harness.repository.checkInRequests.isEmpty())
        assertTrue(harness.offlineQueueStore.getAll().isEmpty())
    }

    // ---- taking the photo back off ----

    @Test
    fun `removing the photo deletes the file and clears every trace of it`() = harness.attendanceTest {
        val vm = started()
        capture(vm)

        vm.onRemovePhoto()

        verify { harness.photoFileStore.delete(photoFile.absolutePath) }
        assertNull(vm.uiState.value.capturedPhotoUri)
        assertNull(vm.uiState.value.uploadedPhotoKey)
        assertNull(vm.uiState.value.localPhotoFilePath)
    }

    /** A declared status demands a photo, so removing it puts the requirement back. */
    @Test
    fun `a declared status is short of its photo again once the photo is removed`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        vm.onReasonSelected(studentReasons().first())
        capture(vm)
        assertTrue(vm.uiState.value.isPhotoSatisfied)

        vm.onRemovePhoto()

        assertTrue(vm.uiState.value.isPhotoRequired)
        assertFalse(vm.uiState.value.isPhotoSatisfied)
    }

    // ---- the sweep ----

    /**
     * Those records are scoped per user, the photo directory is not, and a punch waiting for its own
     * account to come back still owns its file. Sweeping on the signed-in account's view alone
     * deleted the evidence out from under it.
     */
    @Test
    fun `the sweep keeps every photo that still has an owner, including another account's`() = harness.attendanceTest {
        harness.evidenceStore.save(punchEvidence(photoFilePath = "/photos/evidence.jpg"))
        harness.offlineQueueStore.add(pendingPunch(localPhotoFilePath = "/photos/queued.jpg"))
        harness.failedPunchStore.add(failedPunch(photoFilePath = "/photos/refused.jpg"))
        AttendanceOfflineQueueStore(harness.preferences) { "user-2" }
            .add(pendingPunch(clientRequestId = "queued-2", localPhotoFilePath = "/photos/other-account.jpg"))
        AttendanceFailedPunchStore(harness.preferences, harness.photoFileStore) { "user-2" }
            .add(failedPunch(clientRequestId = "refused-2", photoFilePath = "/photos/other-refusal.jpg"))

        val vm = started()
        capture(vm)
        vm.refresh()
        settle()

        // The sweep runs on every evidence refresh, so it is the last one that answers for the
        // state the test just built.
        val sweeps = mutableListOf<Set<String>>()
        verify { harness.photoFileStore.deleteUnreferenced(capture(sweeps)) }
        assertEquals(
            setOf(
                "/photos/evidence.jpg",
                "/photos/queued.jpg",
                "/photos/refused.jpg",
                "/photos/other-account.jpg",
                "/photos/other-refusal.jpg",
                photoFile.absolutePath
            ),
            sweeps.last()
        )
        // The account signed in still cannot see the other one's queue through its own reads.
        assertEquals(listOf("queued-1"), harness.offlineQueueStore.getAll().map { it.clientRequestId })
    }
}
