package com.android.core.common.files

object StorageReference {

    // Mirrors Core's PRIVATE_FOLDERS (src/shared/utils/storage.ts): a folder missing here is fetched from the
    // CDN, which answers 403 for a private object, so the preview stays blank (SG-495).
    private val PRIVATE_FOLDERS = listOf(
        "letters",
        "submissions",
        "alumni/ijazah",
        "attendance",
        "violations",
        "incoming-letters",
        "dispositions",
        "outgoing-letters",
        "outgoing-letter-drafts",
        "data-requests",
        "data-request-forms",
        "temp",
    )

    const val DOWNLOAD_ROUTE_PREFIX = "api/files/"

    fun isPrivate(reference: String): Boolean {
        val key = toObjectKey(reference) ?: return false
        return PRIVATE_FOLDERS.any { "/$key".contains("/$it/") }
    }

    fun toObjectKey(reference: String): String? {
        var value = reference.trim()
        if (value.isEmpty()) return null

        if (value.startsWith("http", ignoreCase = true)) {
            val withoutScheme = value.substringAfter("://", missingDelimiterValue = "")
            if (withoutScheme.isEmpty() || !withoutScheme.contains('/')) return null
            value = withoutScheme.substringAfter('/')
        }

        value = value.removePrefix("/")
        if (value.startsWith(DOWNLOAD_ROUTE_PREFIX)) {
            value = value.removePrefix(DOWNLOAD_ROUTE_PREFIX)
        }

        return value.substringBefore('?').takeIf { it.isNotEmpty() }
    }
}
