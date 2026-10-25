package com.android.core.common.session

import com.android.core.common.Resource

class ChangePasswordUseCase(
    private val repository: ChangePasswordRepository
) {
    suspend operator fun invoke(
        currentPassword: String,
        newPassword: String
    ): Resource<Unit> = repository.changePassword(currentPassword, newPassword)
}
