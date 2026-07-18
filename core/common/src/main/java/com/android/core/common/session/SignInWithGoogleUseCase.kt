package com.android.core.common.session

import com.android.core.common.Resource

/**
 * Exchanges a Google ID token for a Core bearer token. Synchronous Resource variant, matching
 * [GetSessionUseCase] / [SignOutUseCase].
 */
class SignInWithGoogleUseCase(
    private val socialAuthRepository: SocialAuthRepository
) {
    suspend operator fun invoke(idToken: String): Resource<String> =
        socialAuthRepository.signInWithGoogle(idToken)
}
