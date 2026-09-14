package com.android.feature.auth.ui.school

/**
 * One row of the school picker.
 *
 * [logoUrl] is an address on the central host rather than a bundled drawable since SG-4: a school
 * added there has to appear in the picker without an app release, and its logo comes with it. It is
 * null for the development flavor's own entries, which name servers that are not in that list.
 */
data class SchoolUiModel(
    val npsn: String,
    val name: String,
    val baseUrl: String,
    val logoUrl: String?
)
