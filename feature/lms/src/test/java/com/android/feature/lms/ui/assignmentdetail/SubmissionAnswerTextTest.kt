package com.android.feature.lms.ui.assignmentdetail

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The outbound half of the plain-text ⇄ rich-HTML bridge (AND-91). The server stores the answer as
 * sanitized HTML, so anything a student types that looks like markup has to be escaped before it is
 * sent — otherwise `sanitize-html` would either strip it or, worse, keep it as real markup.
 *
 * (`toPlain` is not covered here: it delegates to `HtmlCompat`, which needs an Android runtime.)
 */
class SubmissionAnswerTextTest {

    @Test
    fun `plain text is escaped so typed markup survives as text`() {
        assertEquals(
            "Gunakan tag &lt;b&gt; &amp; &lt;i&gt;",
            SubmissionAnswerText.toHtml("Gunakan tag <b> & <i>"),
        )
    }

    @Test
    fun `line breaks become br so they round-trip instead of collapsing`() {
        assertEquals("Baris satu<br>Baris dua", SubmissionAnswerText.toHtml("Baris satu\nBaris dua"))
    }

    @Test
    fun `a blank answer clears the field rather than storing whitespace`() {
        assertEquals("", SubmissionAnswerText.toHtml(""))
        assertEquals("", SubmissionAnswerText.toHtml("   \n  "))
    }

    @Test
    fun `an ampersand is escaped once, not twice`() {
        assertEquals("Rp5 &amp; Rp10", SubmissionAnswerText.toHtml("Rp5 & Rp10"))
    }
}
