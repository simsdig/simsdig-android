package com.android.core.common.session

import com.android.core.common.Resource

interface ChangePasswordRepository {

    /** A refused current password is a form error (`E-200005`), never a session expiry. */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): Resource<Unit>
}
