package com.android.core.common.user.editor

/**
 * Which of a profile's fields the current surface may see and write.
 *
 * The self-service editor (`PATCH /api/users/me`) and the admin editor (`PATCH /api/users/{id}`)
 * drive the *same* `v.variant('type', …)` payload — the self-service variant simply ignores the
 * school-managed columns. Quoting Core's schema: *"Identity numbers (nik, nisn, nipd, nip) are
 * school-managed — self-service updates ignore them."*
 *
 * So the two forms are one field list under two policies, not two field lists. [ProfileFieldBuilder]
 * reads this to decide what to emit and what to mark `isEditable`; nothing else about the field
 * list changes.
 */
data class ProfileFieldPolicy(
    /** `nik`, `nisn`, `nipd`, `nip` — school-managed, read-only for the owner of the profile. */
    val identityNumbersEditable: Boolean,
    /** `name` and `email` on the account — only an admin may rewrite them. */
    val accountFieldsEditable: Boolean,
    /** `registrationType` and `entryDate` — set by the school when the student is enrolled. */
    val enrollmentFieldsEditable: Boolean,
    /**
     * The columns only the school's own record-keeping fills in: `skhun`, `seniorHighSchool`, the
     * two PAUD flags, and — for guru and tendik — `familyCardNumber` plus the parent block. Edit
     * Profil has never shown them, and this is not the task that starts.
     */
    val schoolRecordFieldsVisible: Boolean = false,
    /**
     * `kpsPkh`, `kip`, `pip` and the two PIP reasons. Rendered only by the admin form…
     */
    val welfareFieldsVisible: Boolean = false,
    /**
     * …and writable only by a `manage:all` holder. Core's `stripKpsKipPipFields` deletes the whole
     * group from a request raised by anyone else *before* validation, so an operator who typed into
     * them would get a success response and no change. Read-only is the honest rendering.
     */
    val welfareFieldsEditable: Boolean = false,
    /** Numeric bounds; see [ProfileFieldRules] for why the two editors disagree. */
    val rules: ProfileFieldRules = ProfileFieldRules.SelfService,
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
         * unlocked, the school's own record columns added, and the welfare group shown — writable
         * only when [canManageAll], since without it the server discards those five keys silently.
         */
        fun admin(canManageAll: Boolean) = ProfileFieldPolicy(
            identityNumbersEditable = true,
            accountFieldsEditable = true,
            enrollmentFieldsEditable = true,
            schoolRecordFieldsVisible = true,
            welfareFieldsVisible = true,
            welfareFieldsEditable = canManageAll,
            rules = ProfileFieldRules.Server,
        )
    }
}
