package com.android.feature.directory.domain.model

/**
 * One row in any of the three directories.
 *
 * Core deliberately keeps list rows lean — its own comment on the student select reads *"Sensitive
 * data (parent info, health data, social aid status) only accessible via detail endpoint"* — so the
 * fields here are the union of what the three list endpoints return, and most are null for two of
 * the three kinds.
 *
 * [id] is the *profile* id (student/teacher/staff), [userId] the account behind it. The detail and
 * edit screens (AND-74, AND-76) key off [userId], since `PATCH /api/users/{userId}` is the one
 * write endpoint for all three.
 */
data class DirectoryPerson(
    val id: String,
    val userId: String,
    val name: String,
    val imageUrl: String?,
    val email: String?,
    val gender: Gender?,
    /** Siswa only. */
    val classId: String?,
    val className: String?,
    val nisn: String?,
    val nipd: String?,
    val nik: String?,
    /** Guru & tendik only. */
    val nip: String?,
    val birthPlace: String?,
    val birthDate: String?,
    /**
     * Raw server value. Free-form `String?` in Prisma, so an unrecognised code still renders (as
     * itself) instead of vanishing; [EmploymentStatus] only supplies the known labels and the
     * filter options.
     */
    val employmentStatus: String?,
) {
    val employmentStatusLabel: String?
        get() = employmentStatus?.takeIf { it.isNotBlank() }?.let { raw ->
            EmploymentStatus.fromApi(raw)?.label ?: raw
        }
}

/** A page of directory rows plus the cursor the caller needs to ask for the next one. */
data class DirectoryPage(
    val people: List<DirectoryPerson>,
    val page: Int,
    val limit: Int,
    val total: Int,
) {
    /** `page * limit < total` — the server reports the full count, not a next-page flag. */
    val hasMore: Boolean get() = page * limit < total
}
