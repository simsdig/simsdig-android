package com.android.feature.cbt.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Developer Options alone is evidence, not a refusal (SG-460): on Infinix XOS, USB or Wireless debugging can
 * stay on after the menu is switched off, and the student must be told which one and how to reach it.
 */
class DebuggingFindingTest {

    private fun debugging(vararg on: DebugSetting) = ExamIntegrityFinding(
        signal = ExamIntegritySignal.DEBUGGING,
        detail = on.joinToString(",") { it.key },
        debugSettings = on.toSet(),
    )

    @Test
    fun `the settings read as on map to their server keys`() {
        val on = DebugSetting.on(adb = true, adbWifi = false, developerOptions = true, debuggableBuild = false)

        assertEquals(setOf(DebugSetting.USB_DEBUGGING, DebugSetting.DEVELOPER_OPTIONS), on)
        assertEquals(listOf("adb", "developer_options"), on.map { it.key })
        assertTrue(DebugSetting.on(adb = false, adbWifi = false, developerOptions = false, debuggableBuild = false).isEmpty())
    }

    @Test
    fun `developer options on its own does not block`() {
        assertFalse(debugging(DebugSetting.DEVELOPER_OPTIONS).blocking)
    }

    @Test
    fun `usb debugging, wireless debugging or a debug build block`() {
        assertTrue(debugging(DebugSetting.USB_DEBUGGING).blocking)
        assertTrue(debugging(DebugSetting.WIRELESS_DEBUGGING, DebugSetting.DEVELOPER_OPTIONS).blocking)
        assertTrue(debugging(DebugSetting.DEBUGGABLE_BUILD).blocking)
    }

    @Test
    fun `a finding that names no setting keeps blocking`() {
        assertTrue(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING).blocking)
        assertTrue(ExamIntegrityFinding(ExamIntegritySignal.ROOT).blocking)
    }

    /** The Infinix case: the toggles are hidden with the menu, so the way out is to show the menu again first. */
    @Test
    fun `debugging left on after developer options is off says to turn the menu back on first`() {
        val message = debugging(DebugSetting.USB_DEBUGGING).message

        assertEquals(
            "USB debugging masih aktif walaupun Opsi Pengembang sudah dimatikan. Nyalakan lagi Opsi Pengembang, " +
                "matikan USB debugging, lalu matikan Opsi Pengembang dan coba lagi.",
            message,
        )
    }

    @Test
    fun `with developer options on the message names every debugging setting still on`() {
        val message = debugging(
            DebugSetting.USB_DEBUGGING,
            DebugSetting.WIRELESS_DEBUGGING,
            DebugSetting.DEVELOPER_OPTIONS,
        ).message

        assertEquals(
            "USB debugging dan Wireless debugging masih aktif. " +
                "Matikan USB debugging dan Wireless debugging di Opsi Pengembang, lalu coba lagi.",
            message,
        )
    }

    @Test
    fun `only a debugging setting offers to open developer options`() {
        assertTrue(debugging(DebugSetting.WIRELESS_DEBUGGING).opensDeveloperOptions)
        assertFalse(debugging(DebugSetting.DEBUGGABLE_BUILD).opensDeveloperOptions)
        assertFalse(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY).opensDeveloperOptions)
    }

    @Test
    fun `other signals keep their own message`() {
        assertEquals(
            ExamIntegritySignal.ROOT.message,
            ExamIntegrityFinding(ExamIntegritySignal.ROOT, detail = "/system/bin/su").message,
        )
        assertEquals(ExamIntegritySignal.DEBUGGING.message, ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING).message)
    }

    @Test
    fun `a debuggable build is not recoverable, so no recheck or lift is offered for it`() {
        assertFalse(debugging(DebugSetting.DEBUGGABLE_BUILD).recoverable)
        assertFalse(debugging(DebugSetting.USB_DEBUGGING, DebugSetting.DEBUGGABLE_BUILD).liftsByItself)
        assertTrue(debugging(DebugSetting.USB_DEBUGGING).recoverable)
    }

    @Test
    fun `only what the observer re-reads lifts by itself`() {
        assertTrue(debugging(DebugSetting.USB_DEBUGGING).liftsByItself)
        assertTrue(ExamIntegrityFinding(ExamIntegritySignal.ACCESSIBILITY_SERVICE).liftsByItself)
        assertTrue(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY).liftsByItself)
        assertFalse(ExamIntegrityFinding(ExamIntegritySignal.SCREEN_RECORDING).liftsByItself)
        assertFalse(ExamIntegrityFinding(ExamIntegritySignal.ROOT).liftsByItself)
        assertFalse(ExamIntegrityFinding(ExamIntegritySignal.EMULATOR).liftsByItself)
    }
}
