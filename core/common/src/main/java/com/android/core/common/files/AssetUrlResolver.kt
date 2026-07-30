package com.android.core.common.files

import com.android.core.common.Resource

/**
 * Turns a stored object reference into a URL a plain, session-less consumer (Coil, `PdfRenderer`'s
 * downloader, `DownloadManager`) can actually fetch.
 *
 * A public asset passes straight through to the CDN. A private one ([StorageReference.isPrivate]) is
 * exchanged — with the session attached — for a short-lived presigned GET URL, because its CDN URL
 * answers `403`.
 */
interface AssetUrlResolver {

    /**
     * @param reference a bare object key, an `api/files/<key>` route, or an absolute URL.
     * @return a directly loadable URL. Presigned URLs expire after 300 seconds — resolve when the
     *   file is about to be shown or downloaded, not ahead of time.
     */
    suspend fun resolve(reference: String): Resource<String>
}
