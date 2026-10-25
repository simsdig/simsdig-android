package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser

/**
 * Re-reads identity (`GET api/users/me`) and permissions (`GET api/users/me/session`, SG-65) and records both (SG-4).
 * All or nothing: a failed half writes no permissions, so someone merely offline keeps their gating.
 */
class SyncSessionUseCase(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
) {

    suspend operator fun invoke(forceRefresh: Boolean = true): Resource<CurrentUser> {
        val result = userRepository.getCurrentUser(forceRefresh = forceRefresh)
        val current = (result as? Resource.Success)?.data ?: return result

        sessionRepository.saveIdentity(
            userId = current.user.id,
            userName = current.user.name,
            userEmail = current.user.email,
            userProfile = current.user.image,
            userType = current.type.name,
        )

        val access = userRepository.getSessionAccess()
        val granted = (access as? Resource.Success)?.data
            ?: return Resource.Error(access.message ?: ACCESS_UNAVAILABLE)

        sessionRepository.savePermissions(granted.permissions)

        return result
    }

    private companion object {
        const val ACCESS_UNAVAILABLE = "Gagal membaca hak akses"
    }
}
