package com.android.feature.cbt.ui.examstart

import com.android.core.common.Resource
import com.android.feature.cbt.FakeCbtRepository
import com.android.feature.cbt.attemptStart
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.DebugSetting
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.record
import com.android.feature.cbt.silenceAndroidLog
import com.android.feature.cbt.startRefusal
import com.android.feature.cbt.util.ExamLocation
import com.android.feature.cbt.util.ExamStartIntegrityGate
import com.android.feature.cbt.ui.components.ExamLocationAccess
import com.android.feature.cbt.util.LocationService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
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
 * The passcode screen — the other way into an attempt.
 *
 * It runs the same `ExamStartIntegrityGate` and the same once-only token retry as
 * `ExamDetailViewModel`'s direct-start path, deliberately, so the two cannot drift apart. The same
 * pairs are asserted on both sides for exactly that reason; what is unique here is the passcode
 * field itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamStartViewModelTest {

    private val repository = FakeCbtRepository()
    private val devicePreferences = mockk<CbtDevicePreferences>()
    private val locationService = mockk<LocationService>()
    private val integrityGate = mockk<ExamStartIntegrityGate>()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { devicePreferences.getOrCreateDeviceId() } returns "device-1"
        coEvery { locationService.getStartLocation() } returns ExamLocation(-0.5, 117.1)
        coEvery { integrityGate.clear(any(), any(), any()) } returns cleared()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun cleared(token: String? = "token-1", signals: List<String> = emptyList()) =
        ExamStartIntegrityGate.Clearance.Cleared(signals = signals, integrityToken = token)

    private fun started(
        requireLocation: Boolean = false,
        enforceIntegrity: Boolean = false,
        resume: Boolean = false,
    ) = ExamStartViewModel(
        startExamAttempt = StartExamAttemptUseCase(repository),
        devicePreferences = devicePreferences,
        locationService = locationService,
        integrityGate = integrityGate,
    ).also { it.start("exam-1", requireLocation, enforceIntegrity, resume) }

    // ---- the passcode field ------------------------------------------------------------------------

    /**
     * Uppercased here rather than left to the keyboard. Server codes are always uppercase and the
     * check is a strict string compare, but `KeyboardCapitalization.Characters` only shapes the
     * on-screen keyboard — a paste, dictation, a hardware keyboard or an IME that ignores the hint
     * all still deliver lowercase, and would read as "kode akses salah".
     */
    @Test
    fun `a passcode is uppercased whatever way it was entered`() {
        val vm = started()

        vm.onPasscodeChange("abc123")

        assertEquals("ABC123", vm.uiState.value.passcode)
    }

    @Test
    fun `a passcode is truncated at the field's own limit`() {
        val vm = started()

        vm.onPasscodeChange("a".repeat(100))

        assertEquals(64, vm.uiState.value.passcode.length)
    }

    @Test
    fun `retyping clears the error the last attempt left`() = runTest {
        val vm = started()
        vm.submit()
        advanceUntilIdle()
        assertEquals("Masukkan kode akses ujian", vm.uiState.value.submitError)

        vm.onPasscodeChange("A")

        assertNull(vm.uiState.value.submitError)
    }

    @Test
    fun `a blank passcode fails locally and never reaches the gate`() = runTest {
        val vm = started()

        vm.onPasscodeChange("   ")
        vm.submit()
        advanceUntilIdle()

        assertEquals("Masukkan kode akses ujian", vm.uiState.value.submitError)
        assertFalse(vm.uiState.value.submitting)
        assertFalse(vm.uiState.value.integrityRecheckable)
        coVerify(exactly = 0) { integrityGate.clear(any(), any(), any()) }
        assertTrue(repository.startCalls.isEmpty())
    }

    // ---- submitting --------------------------------------------------------------------------------

    @Test
    fun `a passcode start carries the code, the device and the gate's evidence`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns
            cleared(token = "fresh-token", signals = listOf("DEBUGGING"))
        val vm = started()
        val effects = record(vm.effect)

        vm.onPasscodeChange("abc123")
        vm.submit()
        advanceUntilIdle()

        val call = repository.startCalls.single()
        assertEquals("ABC123", call.passcode)
        assertEquals("device-1", call.deviceId)
        assertEquals("fresh-token", call.integrityToken)
        assertEquals(listOf("DEBUGGING"), call.integritySignals)
        assertEquals(listOf(ExamStartEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
        assertFalse(vm.uiState.value.submitting)
    }

    @Test
    fun `two taps issue one attempt`() = runTest {
        val vm = started()

        vm.onPasscodeChange("ABC123")
        vm.submit()
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
    }

    @Test
    fun `a wrong passcode is shown under the field and leaves the code in place`() = runTest {
        repository.startAnswer = { Resource.Error(CbtErrors.WRONG_PASSCODE) }
        val vm = started()
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(CbtErrors.WRONG_PASSCODE, vm.uiState.value.submitError)
        assertEquals("ABC123", vm.uiState.value.passcode)
        assertFalse(vm.uiState.value.submitting)
        assertTrue(effects.isEmpty())
    }

    // ---- reached from "Lanjutkan Ujian" (SG-480) ----------------------------------------------------

    @Test
    fun `the screen says start or resume after the button that opened it`() {
        assertEquals("Mulai Ujian", started().uiState.value.actionLabel)

        val resume = started(resume = true).uiState.value
        assertEquals("Lanjutkan Ujian", resume.actionLabel)
        assertEquals("Minta kode akses ujian ke pengawas ruangan untuk melanjutkan.", resume.instruction)
    }

    @Test
    fun `a resume sends the code entered and opens the attempt it resumed`() = runTest {
        val vm = started(enforceIntegrity = true, resume = true)
        val effects = record(vm.effect)

        vm.onPasscodeChange("abc123")
        vm.submit()
        advanceUntilIdle()

        val call = repository.startCalls.single()
        assertEquals("ABC123", call.passcode)
        assertEquals("exam-1", call.examId)
        assertEquals(listOf(ExamStartEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
    }

    @Test
    fun `a wrong code on a resume is shown here and the attempt does not open`() = runTest {
        repository.startAnswer = { CbtErrors.attemptStartError(400, errorBody("E-310017", field = "passcode")) }
        val vm = started(resume = true)
        val effects = record(vm.effect)

        vm.onPasscodeChange("WRONG1")
        vm.submit()
        advanceUntilIdle()

        assertEquals("${CbtErrors.WRONG_PASSCODE} (E-310017)", vm.uiState.value.submitError)
        assertEquals("WRONG1", vm.uiState.value.passcode)
        assertFalse(vm.uiState.value.submitting)
        assertTrue(effects.isEmpty())
    }

    // ---- the location sample, which must not drift from the detail screen's ------------------------

    @Test
    fun `a location-gated exam sends the fix it gets`() = runTest {
        val vm = started(requireLocation = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        coVerify(exactly = 1) { locationService.getStartLocation() }
        assertEquals(-0.5, repository.startCalls.single().latitude!!, 0.0001)
    }

    @Test
    fun `an exam that does not ask for a location never looks one up`() = runTest {
        val vm = started(requireLocation = false)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        coVerify(exactly = 0) { locationService.getStartLocation() }
        assertNull(repository.startCalls.single().latitude)
    }

    @Test
    fun `no fix means no start, and the student is told why`() = runTest {
        coEvery { locationService.getStartLocation() } returns null
        val vm = started(requireLocation = true)
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.startCalls.isEmpty())
        assertTrue(effects.isEmpty())
        assertFalse(vm.uiState.value.submitting)
        assertEquals(CbtErrors.LOCATION_UNAVAILABLE, vm.uiState.value.submitError)
    }

    @Test
    fun `location off or not allowed keeps the button disabled and sends nothing`() = runTest {
        val vm = started(requireLocation = true)
        vm.onPasscodeChange("ABC123")

        for (access in listOf(ExamLocationAccess.SERVICE_OFF, ExamLocationAccess.PERMISSION_MISSING)) {
            vm.onLocationAccessChange(access)
            assertEquals(access, vm.uiState.value.locationBlock)
            assertFalse(vm.uiState.value.canSubmit)

            vm.submit()
            advanceUntilIdle()
        }

        assertTrue(repository.startCalls.isEmpty())
        coVerify(exactly = 0) { locationService.getStartLocation() }

        vm.onLocationAccessChange(ExamLocationAccess.READY)
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun `an exam without location is not held back by the location state`() = runTest {
        val vm = started(requireLocation = false)
        vm.onLocationAccessChange(ExamLocationAccess.PERMISSION_MISSING)

        assertNull(vm.uiState.value.locationBlock)
        assertTrue(vm.uiState.value.canSubmit)
    }

    // ---- the device-integrity gate -----------------------------------------------------------------

    @Test
    fun `the gate is told whether this exam enforces integrity, from the nav arg`() = runTest {
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        coVerify { integrityGate.clear("exam-1", "device-1", true) }
    }

    @Test
    fun `a blocked start never reaches the server and joins every finding`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING),
                ExamIntegrityFinding(ExamIntegritySignal.ACCESSIBILITY_SERVICE),
            ),
        )
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.startCalls.isEmpty())
        assertEquals(
            ExamIntegritySignal.DEBUGGING.message + "\n\n" + ExamIntegritySignal.ACCESSIBILITY_SERVICE.message,
            vm.uiState.value.submitError,
        )
        assertTrue(vm.uiState.value.integrityRecheckable)
        assertFalse(vm.uiState.value.submitting)
    }

    @Test
    fun `debugging left on names the setting and offers to open developer options`() = runTest {
        val usb = ExamIntegrityFinding(
            ExamIntegritySignal.DEBUGGING,
            detail = "adb",
            debugSettings = setOf(DebugSetting.USB_DEBUGGING),
        )
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(listOf(usb))
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(usb.message, vm.uiState.value.submitError)
        assertTrue(vm.uiState.value.integrityOpensDeveloperOptions)
    }

    @Test
    fun `a recheck is not offered when any finding is terminal for that device`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING),
                ExamIntegrityFinding(ExamIntegritySignal.EMULATOR),
            ),
        )
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.integrityRecheckable)
    }

    @Test
    fun `a recheck is not offered for a debuggable build, which no setting clears`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(
                ExamIntegrityFinding(
                    ExamIntegritySignal.DEBUGGING,
                    detail = "debuggable_build",
                    debugSettings = setOf(DebugSetting.DEBUGGABLE_BUILD),
                ),
            ),
        )
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.integrityRecheckable)
    }

    @Test
    fun `a recheck re-submits the passcode still in the field with a fresh check`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returns ExamStartIntegrityGate.Clearance.Blocked(
            listOf(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)),
        )
        val vm = started(enforceIntegrity = true)
        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        coEvery { integrityGate.clear(any(), any(), any()) } returns cleared()
        vm.recheckIntegrity()
        advanceUntilIdle()

        assertEquals("ABC123", repository.startCalls.single().passcode)
        assertNull(vm.uiState.value.submitError)
        assertFalse(vm.uiState.value.integrityRecheckable)
    }

    // ---- the Play Integrity token retry --------------------------------------------------------------

    @Test
    fun `a rejected token is retried once with a freshly minted one`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returnsMany
            listOf(cleared(token = "stale-token"), cleared(token = "fresh-token"))
        repository.startAnswer = { call ->
            if (call == 1) startRefusal(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE) else Resource.Success(attemptStart())
        }
        val vm = started(enforceIntegrity = true)
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(listOf("stale-token", "fresh-token"), repository.startCalls.map { it.integrityToken })
        assertEquals(listOf("ABC123", "ABC123"), repository.startCalls.map { it.passcode })
        assertEquals(listOf(ExamStartEffect.NavigateToRunner("exam-1", "attempt-1")), effects)
        assertNull(vm.uiState.value.submitError)
    }

    @Test
    fun `the retry is once only here too`() = runTest {
        val refusal = startRefusal(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE)
        repository.startAnswer = { refusal }
        val vm = started(enforceIntegrity = true)
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(2, repository.startCalls.size)
        assertEquals(
            "${CbtErrors.INTEGRITY_TOKEN_INVALID} (${CbtErrors.INTEGRITY_TOKEN_INVALID_CODE})",
            vm.uiState.value.submitError,
        )
        assertFalse(vm.uiState.value.submitting)
        assertTrue("no attempt was entered", effects.isEmpty())
    }

    @Test
    fun `a retry whose fresh check comes back blocked shows the original refusal`() = runTest {
        coEvery { integrityGate.clear(any(), any(), any()) } returnsMany listOf(
            cleared(),
            ExamStartIntegrityGate.Clearance.Blocked(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT))),
        )
        val refusal = startRefusal(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE)
        repository.startAnswer = { refusal }
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(refusal.message, vm.uiState.value.submitError)
        assertFalse(vm.uiState.value.submitting)
    }

    @Test
    fun `a start refused under another code is not retried`() = runTest {
        val refusal = startRefusal("E-310020")
        repository.startAnswer = { refusal }
        val vm = started(enforceIntegrity = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(refusal.message, vm.uiState.value.submitError)
    }

    @Test
    fun `a device already bound elsewhere is reported as it arrived`() = runTest {
        repository.startAnswer = { Resource.Error(CbtErrors.DEVICE_CONFLICT) }
        val vm = started()

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertEquals(1, repository.startCalls.size)
        assertEquals(CbtErrors.DEVICE_CONFLICT, vm.uiState.value.submitError)
    }

    @Test
    fun `a device id the phone cannot save stops the start with a message`() = runTest {
        coEvery { devicePreferences.getOrCreateDeviceId() } returns null
        val vm = started(requireLocation = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        advanceUntilIdle()

        assertTrue(repository.startCalls.isEmpty())
        coVerify(exactly = 0) { locationService.getStartLocation() }
        coVerify(exactly = 0) { integrityGate.clear(any(), any(), any()) }
        assertFalse(vm.uiState.value.submitting)
        assertEquals(CbtErrors.DEVICE_ID_UNAVAILABLE, vm.uiState.value.submitError)
    }

    @Test
    fun `the code sent is the one submitted, even if the field changes during the wait`() = runTest {
        val vm = started(requireLocation = true)

        vm.onPasscodeChange("ABC123")
        vm.submit()
        vm.onPasscodeChange("ABC1234")
        advanceUntilIdle()

        assertEquals("ABC123", repository.startCalls.single().passcode)
    }
}
