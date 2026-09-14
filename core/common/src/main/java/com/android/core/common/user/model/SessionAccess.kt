package com.android.core.common.user.model

/**
 * What the signed-in account may do, as `GET api/users/me/session` reports it (SG-65).
 *
 * Until SG-4 the app read this off `GET /api/auth/get-session`, which is Better Auth's own route
 * and answers 401 to an OAuth access token by design. Core added this route so an app signed in
 * through the browser can still learn its own access; the values are the ones `withAuth` resolves
 * on every request, so they match what the same account sees on the web.
 */
data class SessionAccess(
    /** Names of the roles the account holds, unexpired ones only. */
    val roles: List<String>,
    /** The flat `action:subject` list [com.android.core.common.access.Ability] is built from. */
    val permissions: List<String>,
    /** An affordance for drawing a menu, never a permission: every homeroom route re-derives it. */
    val isHomeroomTeacher: Boolean
)
