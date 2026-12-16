package com.android.core.common.access

/**
 * The user's permissions from the flat `action:subject` list of `GET api/users/me/session` (SG-65).
 * Mirrors CASL matching on the web: `manage` is a wildcard action and `all` a wildcard subject.
 */
data class Ability(private val rules: List<AccessRule>) {

    fun can(action: String, subject: String): Boolean = rules.any { rule ->
        (rule.action == action || rule.action == "manage") &&
            (rule.subject == subject || rule.subject == "all")
    }

    fun can(access: Access): Boolean = can(access.action, access.subject)

    fun canExactly(access: Access): Boolean =
        rules.any { it.action == access.action && it.subject == access.subject }

    val isEmpty: Boolean get() = rules.isEmpty()

    companion object {
        val EMPTY = Ability(emptyList())

        fun from(permissions: List<String>): Ability {
            val rules = permissions.mapNotNull { raw ->
                val parts = raw.split(":", limit = 2)
                if (parts.size != 2) null else AccessRule(parts[0], parts[1])
            }.toMutableList()

            if (permissions.contains("own:course") ||
                permissions.contains("submit:coursework") ||
                permissions.contains("manage:course")
            ) {
                rules += AccessRule("access", "course")
            }
            // The Prestasi screen admits submitters and verifiers alike, so derive one `access:achievement` rule (CR-450).
            if (permissions.contains("submit:achievement") ||
                permissions.contains("verify:achievement")
            ) {
                rules += AccessRule("access", "achievement")
            }
            // `access:violation` is not a grantable permission on Core: it is derived from submit or manage, so the Pelanggaran entry needs one rule to ask for.
            if (permissions.contains("submit:violation") ||
                permissions.contains("manage:violation")
            ) {
                rules += AccessRule("access", "violation")
            }
            // One Ekstrakurikuler tile serves student and advisor surfaces (CR-560). Literal `contains` checks: the server
            // checks `submit:extracurricular` literally, and `manage:all` still reaches the tile through the `all` wildcard in `can`.
            if (permissions.contains("submit:extracurricular") ||
                permissions.contains("own:extracurricular")
            ) {
                rules += AccessRule("access", "extracurricular")
            }
            if (permissions.contains("manage:facility")) {
                rules += AccessRule("create", "room-booking")
            }

            return Ability(rules)
        }
    }
}
