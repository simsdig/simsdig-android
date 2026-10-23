package com.android.feature.directory.domain.model

import com.android.core.common.user.editor.ProfileOptions

data class DirectoryPerson(
    val id: String,
    val userId: String,
    val name: String,
    val imageUrl: String?,
    val email: String?,
    val gender: Gender?,
    val classId: String?,
    val className: String?,
    val nisn: String?,
    val nipd: String?,
    val nik: String?,
    val nip: String?,
    val birthPlace: String?,
    val birthDate: String?,
    val employmentStatus: String?,
) {
    val employmentStatusLabel: String?
        get() = ProfileOptions.labelFor(ProfileOptions.employmentStatus, employmentStatus)
}

data class DirectoryPage(
    val people: List<DirectoryPerson>,
    val page: Int,
    val limit: Int,
    val total: Int,
) {
    val hasMore: Boolean get() = page * limit < total
}
