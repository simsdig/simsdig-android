package com.android.core.common.files

import com.android.core.common.Resource

/**
 * Turns a stored object reference into a URL a session-less consumer can fetch. A private reference ([StorageReference.isPrivate])
 * is exchanged, with the session attached, for a presigned GET URL because its CDN URL answers 403.
 */
interface AssetUrlResolver {

    suspend fun resolve(reference: String): Resource<String>
}
