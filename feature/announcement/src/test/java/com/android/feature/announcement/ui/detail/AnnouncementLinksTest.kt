package com.android.feature.announcement.ui.detail

import android.content.ActivityNotFoundException
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which links tapped in an announcement body leave the app, and that a link no app can open is
 * reported rather than thrown. The body is loaded under `file:///android_asset/`, so every relative
 * `href` the teacher wrote reaches the WebView callback already resolved to a `file://` URI.
 */
class AnnouncementLinksTest {

    @Test
    fun `web, mail, phone and app links are handed to another app`() {
        assertTrue(isExternalLink("https://sekolah.sch.id/files/jadwal.pdf"))
        assertTrue(isExternalLink("http://example.com"))
        assertTrue(isExternalLink("mailto:tu@sekolah.sch.id"))
        assertTrue(isExternalLink("tel:+62541123456"))
        assertTrue(isExternalLink("whatsapp://send?phone=628123"))
        assertTrue(isExternalLink("zoommtg://zoom.us/join?confno=123"))
    }

    @Test
    fun `the scheme is matched whatever its case`() {
        assertTrue(isExternalLink("HTTPS://example.com"))
        assertFalse(isExternalLink("FILE:///android_asset/lampiran.pdf"))
    }

    @Test
    fun `a relative link resolved under the asset base stays in the app`() {
        assertFalse(isExternalLink("file:///android_asset/lampiran.pdf"))
        assertFalse(isExternalLink("file:///files/jadwal.pdf"))
    }

    @Test
    fun `links that only mean something inside the page stay in the app`() {
        assertFalse(isExternalLink("javascript:alert(1)"))
        assertFalse(isExternalLink("data:text/html,hi"))
        assertFalse(isExternalLink("about:blank"))
        assertFalse(isExternalLink("blob:https://example.com/123"))
        assertFalse(isExternalLink("content://com.simsdig.app.provider/x"))
    }

    @Test
    fun `a string with no scheme at all stays in the app`() {
        assertFalse(isExternalLink(""))
        assertFalse(isExternalLink("lampiran.pdf"))
        assertFalse(isExternalLink("/files/jadwal.pdf"))
        assertFalse(isExternalLink("://nothing"))
    }

    @Test
    fun `a relative link is refused without asking the system for an app`() {
        val launched = mutableListOf<String>()

        assertFalse(openExternalLink("file:///android_asset/lampiran.pdf") { launched += it })
        assertEquals(emptyList<String>(), launched)
    }

    @Test
    fun `a link to an app that is not installed is reported instead of closing the app`() {
        // The android.jar stub cannot construct the real exception, so a mock stands in for it.
        val notFound = mockk<ActivityNotFoundException>(relaxed = true)

        assertFalse(openExternalLink("zoommtg://zoom.us/join?confno=123") { throw notFound })
    }

    @Test
    fun `a link whose app refuses outside callers is reported instead of closing the app`() {
        assertFalse(
            openExternalLink("whatsapp://send?phone=628123") { throw SecurityException("not exported") }
        )
    }

    @Test
    fun `a web link is opened as written, without surrounding spaces`() {
        val launched = mutableListOf<String>()

        assertTrue(openExternalLink(" https://sekolah.sch.id ") { launched += it })
        assertEquals(listOf("https://sekolah.sch.id"), launched)
    }
}
