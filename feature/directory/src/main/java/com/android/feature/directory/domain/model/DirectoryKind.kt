package com.android.feature.directory.domain.model

enum class DirectoryKind {
    STUDENT,
    TEACHER,
    STAFF;

    val title: String
        get() = when (this) {
            STUDENT -> "Siswa"
            TEACHER -> "Guru"
            STAFF -> "Tendik"
        }

    val supportsEmploymentStatus: Boolean
        get() = this != STUDENT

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
