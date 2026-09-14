package com.android.core.common.session

import com.android.core.common.Resource

/**
 * Changes the current user's password. Synchronous Resource variant, matching [SignOutUseCase].
 * Nothing comes back on success — the calling session survives the change, and every other session
 * the account holds is ended by the server.
 */
class ChangePasswordUseCase(
    private val repository: ChangePasswordRepository
) {
    suspend operator fun invoke(
        currentPassword: String,
        newPassword: String
    ): Resource<Unit> = repository.changePassword(currentPassword, newPassword)
}
