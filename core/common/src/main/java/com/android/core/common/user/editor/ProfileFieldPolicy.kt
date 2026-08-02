package com.android.core.common.user.editor

/**
 * Which of a profile's fields the current surface may write.
 *
 * The self-service editor (`PATCH /api/users/me`) and the admin editor (`PATCH /api/users/{id}`)
 * drive the *same* `v.variant('type', …)` payload — the self-service variant simply ignores the
 * school-managed columns. Quoting Core's schema: *"Identity numbers (nik, nisn, nipd, nip) are
 * school-managed — self-service updates ignore them."*
 *
 * So the two forms are one field list under two policies, not two field lists. [ProfileFieldBuilder]
 * reads this to decide `isEditable`; nothing else about the field list changes.
 */
data class ProfileFieldPolicy(
    /** `nik`, `nisn`, `nipd`, `nip` — school-managed, read-only for the owner of the profile. */
    val identityNumbersEditable: Boolean,
    /** `name` and `email` on the account — only an admin may rewrite them. */
    val accountFieldsEditable: Boolean,
    /** `registrationType` and `entryDate` — set by the school when the student is enrolled. */
    val enrollmentFieldsEditable: Boolean,
) {
    companion object {
        /** What a user may change about their own profile in Edit Profil. */
        val SelfService = ProfileFieldPolicy(
            identityNumbersEditable = false,
            accountFieldsEditable = false,
            enrollmentFieldsEditable = false,
        )

        /**
         * The admin form in `:feature:directory`: the same fields with the school-managed ones
         * unlocked. `emailVerified` and `active` are booleans with no field type yet — the admin
         * form adds them alongside its own controls (AND-76).
         */
        val Admin = ProfileFieldPolicy(
            identityNumbersEditable = true,
            accountFieldsEditable = true,
            enrollmentFieldsEditable = true,
        )
    }
}
