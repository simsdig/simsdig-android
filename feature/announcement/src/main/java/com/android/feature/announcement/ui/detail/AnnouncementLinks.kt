package com.android.feature.announcement.ui.detail

import java.util.Locale

/** RFC 3986 scheme: a letter, then letters, digits, `+`, `-` or `.`, ending at the first `:`. */
private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")

/**
 * Schemes that only mean something inside this WebView. The body is loaded under
 * `file:///android_asset/`, so a relative `href` such as `lampiran.pdf` arrives here as `file://`,
 * and handing a `file://` URI to another app throws `FileUriExposedException`. The rest point at
 * this app's own storage or at the page itself, never at something another app should open.
 */
private val INTERNAL_SCHEMES = setOf("file", "content", "javascript", "data", "about", "blob")

/**
 * Whether a link tapped in an announcement body may be offered to another app. Anything with a
 * scheme outside [INTERNAL_SCHEMES] qualifies, so `https:`, `mailto:`, `tel:` and app links such as
 * `whatsapp:` or `zoommtg:` still leave the app.
 */
internal fun isExternalLink(url: String): Boolean {
    val scheme = SCHEME.find(url.trim())?.groupValues?.get(1)?.lowercase(Locale.ROOT) ?: return false
    return scheme !in INTERNAL_SCHEMES
}

/**
 * Hands [url] to [launch] when it may leave the app, and says whether that worked. The body is
 * teacher-written HTML, so the link may name an app that is not installed
 * (`ActivityNotFoundException`) or one that refuses outside callers (`SecurityException`). Any
 * failure is reported instead of thrown, because this runs inside a WebView callback on the main
 * thread, where an exception closes the app.
 */
internal fun openExternalLink(url: String, launch: (String) -> Unit): Boolean {
    if (!isExternalLink(url)) return false
    return try {
        launch(url.trim())
        true
    } catch (e: RuntimeException) {
        false
    }
}
