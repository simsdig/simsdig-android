package com.android.core.common.session

import com.android.core.common.Resource

interface ChangePasswordRepository {

    /**
     * Changes the current user's password. Returns the (possibly rotated) bearer token on success —
     * may be null if the backend does not rotate it. A 401 is mapped to a "wrong current password"
     * domain error, not a session expiry.
     */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        revokeOtherSessions: Boolean
    ): Resource<String?>
}
