package com.android.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The token is read by a machine, not a person: Core parses it into the browser/OS/device columns
 * of the login-history audit trail and decides from it whether the caller is a bot. These pin the
 * shape that parse depends on.
 */
class AppUserAgentTest {

    @Test
    fun `reads as a product token followed by a browser-style comment`() {
        assertEquals(
            "SIMSDIG/2.0.2 (Android 16; SM-A546E; com.simsdig.app)",
            AppUserAgent.format(
                version = "2.0.2",
                androidRelease = "16",
                deviceModel = "SM-A546E",
                packageName = "com.simsdig.app"
            )
        )
    }

    @Test
    fun `reports a flavour install as installed, suffixes and all`() {
        assertEquals(
            "SIMSDIG/2.0.2-dev (Android 14; Pixel 7; com.simsdig.app.dev)",
            AppUserAgent.format(
                version = "2.0.2-dev",
                androidRelease = "14",
                deviceModel = "Pixel 7",
                packageName = "com.simsdig.app.dev"
            )
        )
    }

    // OkHttp rejects a header value carrying a non-ASCII character outright, and an OEM's
    // Build.MODEL is free-form vendor text — an unsanitised one would take down every request on
    // that device.
    @Test
    fun `drops characters an HTTP header cannot carry`() {
        val token = AppUserAgent.format(
            version = "2.0.2",
            androidRelease = "15",
            deviceModel = "Xiaomi Rédmi\tNote",
            packageName = "com.simsdig.app"
        )

        assertEquals("SIMSDIG/2.0.2 (Android 15; Xiaomi RdmiNote; com.simsdig.app)", token)
        assertTrue(token.all { it in ' '..'~' })
    }

    // A model carrying a delimiter would otherwise close the comment early and leave the rest
    // parsing as a separate product — a different client on the same device.
    @Test
    fun `strips the comment delimiters out of the parts`() {
        assertEquals(
            "SIMSDIG/2.0.2 (Android 15; Nokia X20 RM-1234; com.simsdig.app)",
            AppUserAgent.format(
                version = "2.0.2",
                androidRelease = "15",
                deviceModel = "Nokia X20 (RM-1234);",
                packageName = "com.simsdig.app"
            )
        )
    }

    @Test
    fun `names a missing part rather than leaving a hole in the comment`() {
        assertEquals(
            "SIMSDIG/unknown (Android unknown; unknown; com.simsdig.app)",
            AppUserAgent.format(
                version = null,
                androidRelease = "",
                deviceModel = "   ",
                packageName = "com.simsdig.app"
            )
        )
    }

    // Core's bot detection registers the UA parser's `Bots` extension, whose library patterns are
    // anchored to the start of the string (/^(...|ok)http\/([\w\.]+)/i). Leading with the app's own
    // token is the whole reason the transport token may stay on the end without the login row being
    // badged "Terdeteksi bot" again.
    @Test
    fun `leads with the app, so an appended transport token is not what the parser sees first`() {
        val native = AppUserAgent.format(
            version = "2.0.2",
            androidRelease = "16",
            deviceModel = "SM-A546E",
            packageName = "com.simsdig.app"
        ) + " okhttp/4.12.0"

        assertTrue(native.startsWith("SIMSDIG/"))
        assertFalse(native.startsWith("okhttp/"))
    }
}
