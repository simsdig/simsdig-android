package com.android.core.common.access

/**
 * The current user's resolved permissions, built from the flat `action:subject` list
 * `GET api/users/me/session` returns in `permissions` (SG-65; the same list Better Auth's
 * `/api/auth/get-session` puts on `user` for a cookie session).
 *
 * Replicates the CASL `MongoAbility` matching used on the web (`configs/acl.ts`) and mirrored by
 * iOS's `Ability`: a `manage` action is a wildcard over every action on a subject, and the `all`
 * subject is a wildcard over every subject — so `manage:all` grants everything (superadmin).
 * Exact `action:subject` pairs match themselves.
 */
data class Ability(private val rules: List<AccessRule>) {

    /** Whether the user may perform [action] on [subject]. */
    fun can(action: String, subject: String): Boolean = rules.any { rule ->
        (rule.action == action || rule.action == "manage") &&
            (rule.subject == subject || rule.subject == "all")
    }

    /** Whether the user satisfies a typed [Access] requirement. */
    fun can(access: Access): Boolean = can(access.action, access.subject)

    /**
     * Whether the user holds this **exact** `action:subject` grant, ignoring the `manage` and
     * `all` wildcards.
     *
     * For the surfaces where more permission is not "also allowed": sitting an exam is a student
     * action, so an admin holding `manage:all` administers exams on the web without ever being a
     * candidate to take one. Gating Ujian on [can] would open it to every admin; this keeps it to
     * the literal `take:exam` holders. Mirrors iOS's `Ability.canExactly`.
     */
    fun canExactly(access: Access): Boolean =
        rules.any { it.action == access.action && it.subject == access.subject }

    val isEmpty: Boolean get() = rules.isEmpty()

    companion object {
        /** Empty ability — grants nothing. The default before a session loads. */
        val EMPTY = Ability(emptyList())

        /**
         * Builds an [Ability] from raw `action:subject` permission ids, applying the same derived
         * rules the web does in `configs/acl.ts` (mirrored by iOS's `Ability.init(permissions:)`).
         */
        fun from(permissions: List<String>): Ability {
            val rules = permissions.mapNotNull { raw ->
                val parts = raw.split(":", limit = 2)
                if (parts.size != 2) null else AccessRule(parts[0], parts[1])
            }.toMutableList()

            // LMS pages are shared by teacher/student/admin permissions — derive one
            // `access:course` rule so the menu and gating hinge on a single pair.
            if (permissions.contains("own:course") ||
                permissions.contains("submit:coursework") ||
                permissions.contains("manage:course")
            ) {
                rules += AccessRule("access", "course")
            }
            // The Prestasi screen serves submitters and verifiers alike — the backend admits
            // either on `GET`/`POST /api/achievements` and 403s everyone else — so derive one
            // `access:achievement` rule to gate the tile on (CR-450).
            if (permissions.contains("submit:achievement") ||
                permissions.contains("verify:achievement")
            ) {
                rules += AccessRule("access", "achievement")
            }
            // One Ekstrakurikuler tile leads to two surfaces — the student browse list and the
            // advisor console — so it is derived from either side (CR-560). Both are literal
            // `contains` checks: the server verifies `submit:extracurricular` literally
            // (`checkPermission`), while an admin holding `manage:all` still reaches the tile
            // through the `all` wildcard in `can`, so nothing is lost by not expanding it here.
            if (permissions.contains("submit:extracurricular") ||
                permissions.contains("own:extracurricular")
            ) {
                rules += AccessRule("access", "extracurricular")
            }
            // Facility managers can also submit room bookings — a different subject the
            // `manage:facility` wildcard does not reach on its own.
            if (permissions.contains("manage:facility")) {
                rules += AccessRule("create", "room-booking")
            }

            return Ability(rules)
        }
    }
}
