package com.android.feature.lms.ui.assignmentdetail

import androidx.core.text.HtmlCompat

/**
 * Bridges the plain-text editor on this screen and the rich HTML the server stores.
 *
 * The web composes answers in a rich-text editor and `sanitizeRichHtml` keeps the markup, so mobile
 * cannot send raw text: `<` typed by a student would be swallowed as a tag. Text is therefore escaped
 * on the way out and flattened on the way back — formatting authored on the web is lost when a
 * student re-edits from the phone, which is exactly what iOS does (`RichTextHTML.plainText`).
 *
 * Line breaks survive the round trip: `<br>` is an allowed tag server-side, and `HtmlCompat` turns it
 * back into a newline.
 */
object SubmissionAnswerText {

    /** Server HTML → the editor's plain text. */
    fun toPlain(html: String?): String = html
        ?.takeIf { it.isNotBlank() }
        ?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trimEnd() }
        .orEmpty()

    /** The editor's plain text → HTML the sanitizer will keep verbatim. "" clears the answer. */
    fun toHtml(plain: String): String {
        val trimmed = plain.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.lineSequence().joinToString(separator = "<br>") { escape(it) }
    }

    // `&` first, or the escapes below get double-escaped.
    private fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
