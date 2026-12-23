package com.android.feature.cbt.util

import com.android.core.assessment.integrity.PlayIntegrityProvider
import com.android.feature.cbt.domain.model.DebugSetting
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The single choke point every attempt start passes through, shared by the detail screen's
 * direct-start path and the passcode screen so the two cannot drift apart.
 *
 * It does two things in one pass, and the exam's `enforceIntegrity` flag separates them: the local
 * refusal is withheld when the committee has integrity off, but the *evidence* is collected and
 * sent either way. That asymmetry is the whole design — CR-539 stores an empty `signals` array as a
 * positive "client says clean" claim, which is what makes a patched build visible when Google's own
 * verdict disagrees, whereas omitting the field records "did not check".
 *
 * The gate itself is framework-free; the two collaborators it drives are not, so they are mocked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamStartIntegrityGateTest {

    private val checker = mockk<DeviceIntegrityChecker>()
    private val playIntegrity = mockk<PlayIntegrityProvider>()
    private val gate = ExamStartIntegrityGate(checker, playIntegrity)

    @Before
    fun setUp() {
        coEvery { playIntegrity.requestToken(any()) } returns "token-1"
    }

    private fun finding(signal: ExamIntegritySignal, detail: String? = null) =
        ExamIntegrityFinding(signal, detail)

    private suspend fun clear(enforceIntegrity: Boolean) =
        gate.clear(examId = "exam-1", deviceId = "device-1", enforceIntegrity = enforceIntegrity)

    // ---- with the committee's integrity switch off ------------------------------------------------

    @Test
    fun `an exam that does not enforce integrity is never refused, whatever was found`() = runTest {
        every { checker.check() } returns listOf(finding(ExamIntegritySignal.ROOT))

        val clearance = clear(enforceIntegrity = false)

        assertTrue(clearance is ExamStartIntegrityGate.Clearance.Cleared)
    }

    @Test
    fun `the findings are still sent even when they cannot block`() = runTest {
        every { checker.check() } returns listOf(
            finding(ExamIntegritySignal.ROOT),
            finding(ExamIntegritySignal.DEBUGGING),
        )

        val cleared = clear(enforceIntegrity = false) as ExamStartIntegrityGate.Clearance.Cleared

        assertEquals(listOf("ROOT", "DEBUGGING"), cleared.signals)
    }

    // ---- Developer Options alone (SG-460) --------------------------------------------------------

    @Test
    fun `developer options on its own never refuses the start but is still sent`() = runTest {
        every { checker.check() } returns listOf(
            ExamIntegrityFinding(
                ExamIntegritySignal.DEBUGGING,
                detail = "developer_options",
                debugSettings = setOf(DebugSetting.DEVELOPER_OPTIONS),
            ),
        )

        val cleared = clear(enforceIntegrity = true) as ExamStartIntegrityGate.Clearance.Cleared

        assertEquals(listOf("DEBUGGING"), cleared.signals)
    }

    @Test
    fun `usb debugging still on refuses the start with only the blocking findings`() = runTest {
        val usb = ExamIntegrityFinding(
            ExamIntegritySignal.DEBUGGING,
            detail = "adb",
            debugSettings = setOf(DebugSetting.USB_DEBUGGING),
        )
        every { checker.check() } returns listOf(usb)

        val blocked = clear(enforceIntegrity = true) as ExamStartIntegrityGate.Clearance.Blocked

        assertEquals(listOf(usb), blocked.findings)
    }

    /** The warm-up handshake is expensive and the server would not verify the token anyway. */
    @Test
    fun `no token is minted for an exam that does not enforce integrity`() = runTest {
        every { checker.check() } returns emptyList()

        val cleared = clear(enforceIntegrity = false) as ExamStartIntegrityGate.Clearance.Cleared

        assertNull(cleared.integrityToken)
        coVerify(exactly = 0) { playIntegrity.requestToken(any()) }
    }

    // ---- with it on --------------------------------------------------------------------------------

    @Test
    fun `any finding at all refuses the start before the request goes out`() = runTest {
        ExamIntegritySignal.entries.forEach { signal ->
            every { checker.check() } returns listOf(finding(signal))

            val clearance = clear(enforceIntegrity = true)

            assertTrue(signal.name, clearance is ExamStartIntegrityGate.Clearance.Blocked)
            assertEquals(
                signal.name,
                listOf(signal),
                (clearance as ExamStartIntegrityGate.Clearance.Blocked).findings.map { it.signal },
            )
        }
    }

    @Test
    fun `a refusal carries every finding, and the evidence each one came with`() = runTest {
        every { checker.check() } returns listOf(
            finding(ExamIntegritySignal.ACCESSIBILITY_SERVICE, detail = "com.example.remote"),
            finding(ExamIntegritySignal.EXTERNAL_DISPLAY, detail = "HDMI"),
        )

        val blocked = clear(enforceIntegrity = true) as ExamStartIntegrityGate.Clearance.Blocked

        assertEquals(
            listOf("com.example.remote", "HDMI"),
            blocked.findings.map { it.detail },
        )
    }

    @Test
    fun `a refused start never asks Play Integrity for anything`() = runTest {
        every { checker.check() } returns listOf(finding(ExamIntegritySignal.EMULATOR))

        clear(enforceIntegrity = true)

        coVerify(exactly = 0) { playIntegrity.requestToken(any()) }
    }

    /** Bound to this exam and this device, so a token captured from one start cannot vouch for
     *  another. */
    // ---- what a refusal tells the screen ----------------------------------------------------------

    @Test
    fun `a refusal reads as every message, a recheck only when all can be cleared, and the settings button`() {
        val usb = ExamIntegrityFinding(
            ExamIntegritySignal.DEBUGGING,
            detail = "adb",
            debugSettings = setOf(DebugSetting.USB_DEBUGGING),
        )
        val mirroring = finding(ExamIntegritySignal.EXTERNAL_DISPLAY)
        val clearable = ExamStartIntegrityGate.Clearance.Blocked(listOf(usb, mirroring))

        assertEquals("${usb.message}\n\n${mirroring.message}", clearable.message)
        assertTrue(clearable.recheckable)
        assertTrue(clearable.opensDeveloperOptions)

        val rooted = ExamStartIntegrityGate.Clearance.Blocked(listOf(mirroring, finding(ExamIntegritySignal.ROOT)))
        assertFalse(rooted.recheckable)
        assertFalse(rooted.opensDeveloperOptions)
    }

    // ---- the device-only check, for a recheck that sends no start (SG-480) ------------------------

    @Test
    fun `a device-only check never asks Play Integrity for a token`() = runTest {
        every { checker.check() } returns listOf(
            ExamIntegrityFinding(
                ExamIntegritySignal.DEBUGGING,
                detail = "developer_options",
                debugSettings = setOf(DebugSetting.DEVELOPER_OPTIONS),
            ),
        )

        val cleared = gate.clearOnDevice(enforceIntegrity = true) as ExamStartIntegrityGate.Clearance.Cleared

        assertNull(cleared.integrityToken)
        assertEquals(listOf("DEBUGGING"), cleared.signals)
        coVerify(exactly = 0) { playIntegrity.requestToken(any()) }
    }

    @Test
    fun `a device-only check still refuses on what the device itself shows`() = runTest {
        val root = finding(ExamIntegritySignal.ROOT, detail = "su")
        every { checker.check() } returns listOf(root)

        val clearance = gate.clearOnDevice(enforceIntegrity = true)

        assertEquals(ExamStartIntegrityGate.Clearance.Blocked(listOf(root)), clearance)
        coVerify(exactly = 0) { playIntegrity.requestToken(any()) }
    }

    @Test
    fun `a clean device is cleared with a token bound to the exam and the device`() = runTest {
        every { checker.check() } returns emptyList()

        val cleared = clear(enforceIntegrity = true) as ExamStartIntegrityGate.Clearance.Cleared

        assertEquals("token-1", cleared.integrityToken)
        coVerify(exactly = 1) { playIntegrity.requestToken("exam-1:device-1") }
    }

    /**
     * A start that could not mint one goes out unverified rather than refused: a student must not
     * lose an exam slot because Play services happened to be mid-update, because their device has
     * none at all, or because the Cloud project is not provisioned yet. The decision to refuse
     * belongs to a verdict Google actually decoded, which only ever happens server-side.
     */
    @Test
    fun `a token that could not be minted still lets the start through`() = runTest {
        every { checker.check() } returns emptyList()
        coEvery { playIntegrity.requestToken(any()) } returns null

        val cleared = clear(enforceIntegrity = true) as ExamStartIntegrityGate.Clearance.Cleared

        assertNull(cleared.integrityToken)
    }

    // ---- the signals array ---------------------------------------------------------------------

    @Test
    fun `a clean check reports an empty array, not an absent one`() = runTest {
        every { checker.check() } returns emptyList()

        val cleared = clear(enforceIntegrity = false) as ExamStartIntegrityGate.Clearance.Cleared

        assertEquals(
            "an empty array is a positive claim; null would mean 'did not check'",
            emptyList<String>(),
            cleared.signals,
        )
    }

    @Test
    fun `a signal found twice is sent once`() = runTest {
        // The checker can legitimately report the same signal from two probes — CR-539 accepts each
        // value at most once.
        every { checker.check() } returns listOf(
            finding(ExamIntegritySignal.DEBUGGING, detail = "adb over usb"),
            finding(ExamIntegritySignal.DEBUGGING, detail = "adb over wifi"),
            finding(ExamIntegritySignal.ROOT),
        )

        val cleared = clear(enforceIntegrity = false) as ExamStartIntegrityGate.Clearance.Cleared

        assertEquals(listOf("DEBUGGING", "ROOT"), cleared.signals)
    }

    @Test
    fun `the wire values are the enum's own names, with no translation table in between`() = runTest {
        every { checker.check() } returns ExamIntegritySignal.entries.map { finding(it) }

        val cleared = clear(enforceIntegrity = false) as ExamStartIntegrityGate.Clearance.Cleared

        assertEquals(
            listOf("EMULATOR", "ROOT", "DEBUGGING", "ACCESSIBILITY_SERVICE", "EXTERNAL_DISPLAY", "SCREEN_RECORDING"),
            cleared.signals,
        )
    }
}
