package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser

/**
 * Re-reads who is signed in and what they may do, and records both (SG-4).
 *
 * This is the one replacement for `GET /api/auth/get-session`, which the splash, Beranda, the
 * sign-in screen and the letter list each called for exactly this. That endpoint is Better Auth's
 * own and answers 401 to an OAuth access token by design, so the app asks Core's two routes
 * instead: `GET api/users/me` for the identity, which every one of those screens already used for
 * the profile half of the same question, and `GET api/users/me/session` (SG-65) for the roles and
 * permissions that `get-session` used to carry on `user`.
 *
 * The answer is all or nothing. A failed read of either half hands the failure back and writes no
 * permissions — the stored list is left as it was, so someone who is merely offline keeps the
 * gating they had rather than being shown an empty menu.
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

        // Written even when empty: the route answers for every account, so an empty list is the
        // server saying "nothing", not the server saying nothing.
        sessionRepository.savePermissions(granted.permissions)

        return result
    }

    private companion object {
        const val ACCESS_UNAVAILABLE = "Gagal membaca hak akses"
    }
}
