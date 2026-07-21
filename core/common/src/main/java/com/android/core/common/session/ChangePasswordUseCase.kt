package com.android.core.common.session

import com.android.core.common.Resource

/**
 * Changes the current user's password. Synchronous Resource variant, matching
 * [SignInWithGoogleUseCase] / [SignOutUseCase]. Returns the (possibly rotated, possibly null) bearer
 * token on success so the caller can persist it and keep the session valid.
 */
class ChangePasswordUseCase(
    private val repository: ChangePasswordRepository
) {
    suspend operator fun invoke(
        currentPassword: String,
        newPassword: String,
        revokeOtherSessions: Boolean
    ): Resource<String?> =
        repository.changePassword(currentPassword, newPassword, revokeOtherSessions)
}
