package com.android.core.common.session

import com.android.core.common.Resource

interface SocialAuthRepository {

    /**
     * Exchanges a Google ID token for a Core bearer token via POST /api/auth/sign-in/social.
     * Returns the bearer on success. A 401 maps to a domain error meaning the ID token is invalid
     * OR the Google account is not linked to a Core account.
     */
    suspend fun signInWithGoogle(idToken: String): Resource<String>
}
