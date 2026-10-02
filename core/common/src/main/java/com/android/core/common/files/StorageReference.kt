package com.android.core.common.files

/**
 * How a stored object reference should be read back.
 *
 * Not every object the app uploads is public. Letters, assignment submissions, alumni diplomas and
 * every not-yet-committed `temp/` upload are written with a **private** canned ACL, so their CDN URL
 * answers `403 AccessDenied`. The backend serves those from `GET api/files/<key>`, which
 * authenticates the caller and then redirects (307) to a short-lived presigned GET — a bare
 * `AsyncImage`, `OkHttpClient()` or `DownloadManager` request against the CDN cannot load them.
 *
 * This is the Android twin of the web's `getAssetUrl` and iOS's `String+CDN` — one place that
 * decides whether a reference is a public CDN asset or an authenticated one. Pair it with
 * [AssetUrlResolver], which turns a private reference into a URL any of those plain consumers can
 * actually fetch.
 */
object StorageReference {

    /**
     * Folders the backend writes with a private canned ACL. Mirrors the web `PRIVATE_FOLDERS` and
     * iOS's `isPrivateStorageKey`.
     *
     * Object keys look like `<tenant prefix>/<folder>/<unique dir>/<file name>` and the tenant
     * prefix can be multi-segment (`core/dev`), so the folder is matched as a path segment rather
     * than by position.
     */
    private val PRIVATE_FOLDERS = listOf("letters", "submissions", "alumni/ijazah", "attendance", "temp")

    /** Same-origin authenticated download route the backend serves private objects from. */
    const val DOWNLOAD_ROUTE_PREFIX = "api/files/"

    /** True when [reference] resolves to an object stored in one of the [PRIVATE_FOLDERS]. */
    fun isPrivate(reference: String): Boolean {
        val key = toObjectKey(reference) ?: return false
        return PRIVATE_FOLDERS.any { "/$key".contains("/$it/") }
    }

    /**
     * The bare object key for [reference], or `null` when there is nothing to route.
     *
     * Different endpoints persist different shapes and a promoted upload comes back in whichever
     * shape the client submitted, so all of these are accepted: a bare key
     * (`core/letters/17-ab/surat.pdf`), an already-resolved download route
     * (`/api/files/core/letters/17-ab/surat.pdf`), and an absolute URL — either the current CDN host
     * or a legacy one, both of which keep the key as the URL path.
     */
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

        // A presigned URL carries its SigV4 signature in the query string; the key is the path only.
        return value.substringBefore('?').takeIf { it.isNotEmpty() }
    }
}
