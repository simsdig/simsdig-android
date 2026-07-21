package com.android.core.common.session.remote.dto.response

import com.google.gson.annotations.SerializedName

/**
 * Response for POST /api/auth/change-password. The backend returns `{ token, user }`, but only the
 * (possibly rotated) bearer [token] is consumed by the client so the session stays valid after the
 * change — the profile is refreshed separately. [token] may be null when the backend does not rotate
 * it. Extend this if more fields are needed later.
 */
data class ChangePasswordResponse(
    @SerializedName("token")
    val token: String? = null,
)
