package com.android.core.common.session

import com.android.core.common.Resource

interface ChangePasswordRepository {

    /**
     * Changes the current user's password through Core's own route.
     *
     * Success carries nothing: the session that made the call is still the session afterwards. A
     * refused current password is a form error (`E-200005`), never a session expiry.
     */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): Resource<Unit>
}
