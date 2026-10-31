package com.android.coreapp.ui.screen.home.whatsnew

import com.android.coreapp.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The release-note catalogue.
 *
 * Presence in the map is the marker, so the two facts worth pinning are that a listed code finds
 * its own note and that an unlisted one finds nothing — quietly, with no error to notice.
 *
 * Nothing here asserts that `current()` is non-null: the versionCode rises on every upload to Play
 * and the catalogue holds one entry, so such an assertion would be green today and red at the next
 * merge. What *is* pinned about `current()` is that it is an exact-key lookup on
 * `BuildConfig.VERSION_CODE` — a relationship that survives every bump.
 */
class WhatsNewContentTest {

    /** The code the 2.1.1 cut carries. Pinned by value because the note is written for it. */
    private val v211 = 171

    @Test
    fun `the 2_1_1 note is keyed by the version code it was written for`() {
        val release = WhatsNewContent.forVersion(v211)

        assertNotNull(release)
        assertEquals(v211, release!!.versionCode)
        assertEquals("2.1.1", release.versionName)
        assertEquals("Ada yang baru di SIMSDIG", release.title)
        assertEquals(4, release.highlights.size)
        assertTrue(release.highlights.none { it.isBlank() })
    }

    @Test
    fun `the note names the four surfaces 2_1_1 changed`() {
        val highlights = WhatsNewContent.forVersion(v211)!!.highlights

        assertTrue(highlights[0].startsWith("Kartu Pelajar"))
        assertTrue(highlights[1].startsWith("Notifikasi"))
        assertTrue(highlights[2].startsWith("Prestasi"))
        assertTrue(highlights[3].contains("Beranda"))
    }

    /**
     * 2.2.0 reached production as 213, which already marked itself seen on every phone, so its note
     * has to sit on the code that carries it next (SG-220) — and not on the cut's 212 or on 213.
     */
    @Test
    fun `the 2_2_0 note is keyed by the version code that reaches production`() {
        val release = WhatsNewContent.forVersion(215)

        assertEquals("2.2.0", release!!.versionName)
        assertEquals(5, release.highlights.size)
        assertNull(WhatsNewContent.forVersion(212))
        assertNull(WhatsNewContent.forVersion(213))
    }

    /** 2.3.0 is keyed on the cut's 242, which alpha must still hold when main promotes it. */
    @Test
    fun `the 2_3_0 note is keyed by the version code of its cut`() {
        val release = WhatsNewContent.forVersion(242)

        assertEquals(242, release!!.versionCode)
        assertEquals("2.3.0", release.versionName)
        assertEquals("Ada yang baru di SIMSDIG", release.title)
        assertEquals(5, release.highlights.size)
        assertTrue(release.highlights.none { it.isBlank() })
        assertNull(WhatsNewContent.forVersion(241))
        assertNull(WhatsNewContent.forVersion(243))
    }

    /**
     * A release with no entry announces nothing, and says so by answering null rather than by
     * raising anything — which is what makes "only releases we explicitly mark" work without a
     * second flag to keep in sync.
     */
    @Test
    fun `an unlisted version code has nothing to announce`() {
        assertNull(WhatsNewContent.forVersion(v211 - 1))
        assertNull(WhatsNewContent.forVersion(0))
        assertNull(WhatsNewContent.forVersion(-1))
        assertNull(WhatsNewContent.forVersion(Int.MAX_VALUE))
    }

    /** The map is built with `associateBy { it.versionCode }`, so a note is found by its own code. */
    @Test
    fun `every note is filed under its own version code`() {
        val release = WhatsNewContent.forVersion(v211)!!

        assertSame(release, WhatsNewContent.forVersion(release.versionCode))
    }

    /**
     * `current()` is `forVersion(BuildConfig.VERSION_CODE)` and nothing more — no "closest note
     * below", no range. Asserted as an equality between the two so it holds whatever the build
     * number happens to be.
     */
    @Test
    fun `the current build's note is an exact-key lookup, never an approximate one`() {
        assertEquals(WhatsNewContent.forVersion(BuildConfig.VERSION_CODE), WhatsNewContent.current())
    }

    @Test
    fun `a release is compared by value, so the modal can be closed by identity of content`() {
        val one = WhatsNewRelease(171, "2.1.1", "Judul", listOf("Satu"))
        val other = WhatsNewRelease(171, "2.1.1", "Judul", listOf("Satu"))

        assertEquals(one, other)
        assertEquals(one.hashCode(), other.hashCode())
    }
}
