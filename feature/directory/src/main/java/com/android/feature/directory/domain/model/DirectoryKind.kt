package com.android.feature.directory.domain.model

/**
 * The three populations the directory browses. Core serves them from three sibling endpoints that
 * share one envelope, one pagination contract and (for guru/tendik) one row shape, so a single
 * screen renders all three and only the copy and the available filters vary.
 */
enum class DirectoryKind {
    STUDENT,
    TEACHER,
    STAFF;

    /** Screen title and the noun used in empty/error copy. */
    val title: String
        get() = when (this) {
            STUDENT -> "Siswa"
            TEACHER -> "Guru"
            STAFF -> "Tendik"
        }

    /**
     * Only guru and tendik carry `employmentStatus`; a student row has no such field and the
     * endpoint rejects nothing but silently ignores it, so the chip is hidden rather than inert.
     */
    val supportsEmploymentStatus: Boolean
        get() = this != STUDENT

    /** Server-side `search` matches name + NISN/NIPD for siswa, name + NIP for guru/tendik. */
    val searchPlaceholder: String
        get() = when (this) {
            STUDENT -> "Cari nama, NISN atau NIPD"
            else -> "Cari nama atau NIP"
        }

    companion object {
        fun fromRoute(value: String?): DirectoryKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STUDENT
    }
}
