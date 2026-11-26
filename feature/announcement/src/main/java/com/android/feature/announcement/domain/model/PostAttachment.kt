package com.android.feature.announcement.domain.model

import java.net.URLDecoder

data class PostAttachment(
    val type: String,
    val url: String
) {
    /**
     * The server sends no file name, so it is the last path segment of [url], percent-decoded. It is
     * also the name the file is saved under, so a separator decoded from `%2F` cannot name a folder.
     */
    val fileName: String = fileNameOf(url)

    val isPhoto: Boolean get() = type.equals("PHOTO", ignoreCase = true)

    val isDocument: Boolean get() = type.equals("DOCUMENT", ignoreCase = true)
}

private fun fileNameOf(url: String): String {
    val address = url.substringBefore('?').substringBefore('#')
    val path = if ("://" in address) address.substringAfter("://").substringAfter('/', "") else address
    val segment = path.substringAfterLast('/')
    // A path keeps a literal `+`, while URLDecoder would turn it into a space.
    val decoded = runCatching { URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8") }.getOrDefault(segment)
    return decoded.replace('/', '_').replace('\\', '_').ifBlank { "Lampiran" }
}
