package com.android.core.common.access

/**
 * The current user's resolved permissions, built from the flat `action:subject` list
 * `GET /api/auth/get-session` returns in `user.permissions`.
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
            // Facility managers can also submit room bookings — a different subject the
            // `manage:facility` wildcard does not reach on its own.
            if (permissions.contains("manage:facility")) {
                rules += AccessRule("create", "room-booking")
            }

            return Ability(rules)
        }
    }
}
