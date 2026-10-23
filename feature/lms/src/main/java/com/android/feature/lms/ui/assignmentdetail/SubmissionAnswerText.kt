package com.android.feature.lms.ui.assignmentdetail

import androidx.core.text.HtmlCompat

/**
 * The server stores rich HTML and keeps the markup, so raw text cannot be sent: a typed `<` would
 * be swallowed as a tag. Escape on the way out, flatten on the way back.
 */
object SubmissionAnswerText {

    fun toPlain(html: String?): String = html
        ?.takeIf { it.isNotBlank() }
        ?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trimEnd() }
        .orEmpty()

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
