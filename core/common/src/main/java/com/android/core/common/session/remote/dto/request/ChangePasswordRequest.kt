package com.android.core.common.session.remote.dto.request

import com.google.gson.annotations.SerializedName

/**
 * Body for `PATCH api/users/me/password`: `{ "currentPassword": "...", "newPassword": "..." }`.
 *
 * There is no `revokeOtherSessions` any more. Better Auth took it as a choice; Core's route makes
 * it the rule — the session that changed the password stays and every other one ends — so the app
 * says so on the screen instead of offering a box.
 */
data class ChangePasswordRequest(
    @SerializedName("currentPassword")
    val currentPassword: String,
    @SerializedName("newPassword")
    val newPassword: String,
)
