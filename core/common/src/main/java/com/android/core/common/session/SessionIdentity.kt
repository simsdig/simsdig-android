package com.android.core.common.session

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Who is signed in and at which school, as stored on the device: the account's opaque id and the school's base URL.
 * The two are read from one snapshot, so a sign-in or sign-out is never seen half applied.
 */
data class SessionIdentity(
    val userId: String?,
    val schoolBaseUrl: String?
) {

    /** Parsed the way the network layer parses the base URL, so a host OkHttp reaches is never reported blank. */
    val schoolHost: String?
        get() = schoolBaseUrl?.toHttpUrlOrNull()?.host
}
