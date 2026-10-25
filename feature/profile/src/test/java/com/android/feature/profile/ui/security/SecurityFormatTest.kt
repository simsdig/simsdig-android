package com.android.feature.profile.ui.security

import com.android.feature.profile.NOW
import com.android.feature.profile.activeSession
import com.android.feature.profile.domain.model.DeviceIdentity
import com.android.feature.profile.domain.model.DeviceKind
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.SignInMethod
import com.android.feature.profile.historyEntry
import com.android.feature.profile.linkedAccount
import com.android.feature.profile.passkey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class SecurityFormatTest {

    private val wita = ZoneId.of("Asia/Makassar")

    private fun ago(seconds: Long) = SecurityFormat.relative(NOW.minusSeconds(seconds), NOW, wita)

    @Test
    fun `recent times read as relative, older ones as a date`() {
        assertEquals("baru saja", ago(30))
        assertEquals("5 menit lalu", ago(5 * 60))
        assertEquals("3 jam lalu", ago(3 * 3_600))
        assertEquals("kemarin", ago(30 * 3_600))
        assertEquals("4 hari lalu", ago(4 * 86_400))
        assertEquals("8 Okt 2026", ago(10 * 86_400))
    }

    @Test
    fun `a time a little ahead of the phone's clock is still just now`() {
        assertEquals("baru saja", SecurityFormat.relative(NOW.plusSeconds(90), NOW, wita))
    }

    @Test
    fun `a session row names the browser and address, and drops what is missing`() {
        assertEquals("Chrome • 10.3.0.21", SecurityFormat.sessionDetail(activeSession(browserName = "Chrome")))
        assertEquals("10.3.0.21", SecurityFormat.sessionDetail(activeSession(browserName = null)))
        assertNull(SecurityFormat.sessionDetail(activeSession(browserName = null, ip = null)))
        assertEquals("Masuk 3 hari lalu • Aktif 1 jam lalu", SecurityFormat.sessionActivity(activeSession(), NOW, wita))
    }

    @Test
    fun `a passkey row says when it was added and whether it was ever used`() {
        assertEquals("Ditambahkan 8 Okt 2026 • belum pernah dipakai", SecurityFormat.passkeyActivity(passkey(), NOW, wita))
        val used = passkey().copy(lastUsedAt = NOW.minusSeconds(120))
        assertEquals("Ditambahkan 8 Okt 2026 • dipakai 2 menit lalu", SecurityFormat.passkeyActivity(used, NOW, wita))
    }

    @Test
    fun `a provider linked twice lists both addresses once each`() {
        assertEquals("Belum terhubung", SecurityFormat.linkStatus(emptyList()))
        assertEquals("Terhubung", SecurityFormat.linkStatus(listOf(linkedAccount(email = null))))
        assertEquals(
            "Terhubung · a@gmail.com, b@gmail.com",
            SecurityFormat.linkStatus(
                listOf(linkedAccount(email = "a@gmail.com"), linkedAccount(email = "b@gmail.com"), linkedAccount(email = "a@gmail.com")),
            ),
        )
        assertEquals(LinkProvider.GOOGLE, linkedAccount().provider)
    }

    @Test
    fun `a history row says how, from where, and leaves out a method it does not know`() {
        assertEquals("Passkey • 10.3.0.21 • ID", SecurityFormat.historyDetail(historyEntry("h-1", SignInMethod.PASSKEY)))
        assertEquals("10.3.0.21 • ID", SecurityFormat.historyDetail(historyEntry("h-2", method = null)))
    }

    @Test
    fun `a history row names the browser, unless the browser is already its title`() {
        val chrome = historyEntry("h-1").copy(browserName = "Chrome")
        assertEquals("Kata Sandi • Chrome • 10.3.0.21 • ID", SecurityFormat.historyDetail(chrome))
        val browserOnly = chrome.copy(osName = null, osVersion = null, deviceVendor = null, deviceModel = null)
        assertEquals("Chrome", browserOnly.deviceLabel)
        assertEquals("Kata Sandi • 10.3.0.21 • ID", SecurityFormat.historyDetail(browserOnly))
    }

    @Test
    fun `a sign-in from Chrome on Android, whose reduced user agent says model K, is named by its system`() {
        // The row the staging server returned for a web sign-in from Chrome on Android.
        val chrome = historyEntry("h-1").copy(
            browserName = "Chrome",
            osName = "Android",
            osVersion = null,
            deviceVendor = null,
            deviceModel = "K",
        )
        assertEquals("Android", chrome.deviceLabel)
        assertEquals("Kata Sandi • Chrome • 10.3.0.21 • ID", SecurityFormat.historyDetail(chrome))
        assertEquals("Android", activeSession(vendor = null, model = "K", browserName = "Chrome").deviceLabel)
    }

    @Test
    fun `a device is named by its model, else its system, else its browser`() {
        assertEquals("Infinix X6739", DeviceIdentity.label("Infinix", "X6739", "Android", browser = null))
        assertEquals("iOS 18", DeviceIdentity.label(null, " ", "iOS", "18", browser = "Safari"))
        assertEquals("Firefox", DeviceIdentity.label(null, null, null, browser = "Firefox"))
        assertEquals("Perangkat tidak dikenal", DeviceIdentity.label(null, null, null, browser = null))
    }

    @Test
    fun `a native app with no device type is still a phone, and a desktop is the absence of one`() {
        assertEquals(DeviceKind.PHONE, DeviceIdentity.kind(deviceType = null, osName = "Android"))
        assertEquals(DeviceKind.PHONE, DeviceIdentity.kind(deviceType = null, osName = "iOS"))
        assertEquals(DeviceKind.TABLET, DeviceIdentity.kind(deviceType = "tablet", osName = "Android"))
        assertEquals("an iPad from the native app sends no device type", DeviceKind.TABLET, DeviceIdentity.kind(deviceType = null, osName = "iPadOS"))
        assertEquals(DeviceKind.COMPUTER, DeviceIdentity.kind(deviceType = null, osName = "Windows"))
    }
}
