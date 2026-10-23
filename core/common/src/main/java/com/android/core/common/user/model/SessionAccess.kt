package com.android.core.common.user.model

/** What the account may do, from `GET api/users/me/session` (SG-65); matches what the same account sees on the web. */
data class SessionAccess(
    val roles: List<String>,
    val permissions: List<String>,
    /** An affordance for drawing a menu, never a permission: every homeroom route re-derives it. */
    val isHomeroomTeacher: Boolean
)
