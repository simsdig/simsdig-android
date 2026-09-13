package com.android.core.common.schools

/**
 * One school the app may sign into, as the central host lists it (SG-4).
 *
 * Every school runs its own Core instance, so [baseUrl] is what the picker commits to
 * [com.android.core.common.SchoolProvider]: the OAuth discovery document, the token exchange and
 * every API call after it are read from that host. It always ends in a single `/`, because the rest
 * of the app appends relative paths to it.
 *
 * [npsn] is the national school number, unique per school and the only stable identity here — a
 * school may be renamed or move to another host, and the app still has to recognise the one that
 * was picked last time.
 */
data class School(
    val npsn: String,
    val name: String,
    val baseUrl: String,
    val logoUrl: String?
)
