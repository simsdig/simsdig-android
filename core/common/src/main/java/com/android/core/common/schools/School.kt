package com.android.core.common.schools

/** [baseUrl] always ends in a single `/`. [npsn] is the only stable identity: a school may be renamed or move host. */
data class School(
    val npsn: String,
    val name: String,
    val baseUrl: String,
    val logoUrl: String?
)
