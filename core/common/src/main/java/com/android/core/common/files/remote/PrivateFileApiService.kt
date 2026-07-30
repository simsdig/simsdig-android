package com.android.core.common.files.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Streaming

/**
 * The authenticated download route for privately stored objects (letters, assignment submissions,
 * alumni diplomas, staged `temp/` uploads).
 *
 * Answers `307` with the presigned GET URL in `Location`; that URL expires after 300 seconds, so
 * resolve on demand rather than caching the result.
 *
 * Bound to the `named("privateFileRetrofit")` client, which does **not** follow redirects — the
 * point of the call is the `Location` header, and following it would hand the storage host an
 * `Authorization` header on top of the URL's own signature.
 */
interface PrivateFileApiService {

    /**
     * @param key the full storage object key, slash-separated. Sent `encoded = true` so its
     *   separators stay path separators (`api/files/core/letters/17-ab/surat.pdf`), which also keeps
     *   the file extension visible to previewers.
     */
    @Streaming
    @GET("api/files/{key}")
    suspend fun resolvePrivateFile(
        @Path("key", encoded = true) key: String
    ): Response<ResponseBody>
}
