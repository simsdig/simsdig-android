package com.android.feature.cbt.ui.util

import android.text.Html

/** The exam `description` is sanitized rich-text HTML from the owner; the detail screen shows it as plain text. */
internal object ExamRichTextUtils {
    fun plainText(html: String): String =
        Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString().trim()
}
