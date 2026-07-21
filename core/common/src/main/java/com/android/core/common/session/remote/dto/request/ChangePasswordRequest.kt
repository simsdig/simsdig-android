package com.android.core.common.session.remote.dto.request

import com.google.gson.annotations.SerializedName

/**
 * Body for POST /api/auth/change-password:
 * `{ "currentPassword": "...", "newPassword": "...", "revokeOtherSessions": false }`.
 *
 * [revokeOtherSessions] is optional per the backend; sending `false` is harmless when the user
 * leaves the "keluar dari perangkat lain" checkbox unchecked.
 */
data class ChangePasswordRequest(
    @SerializedName("currentPassword")
    val currentPassword: String,
    @SerializedName("newPassword")
    val newPassword: String,
    @SerializedName("revokeOtherSessions")
    val revokeOtherSessions: Boolean = false,
)
