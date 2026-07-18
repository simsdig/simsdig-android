package com.android.core.common.session.remote

import com.android.core.common.session.remote.dto.request.SocialSignInRequest
import com.android.core.common.session.remote.dto.response.SocialSignInResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Native Google sign-in exchange (send Google ID token, receive a Core bearer token).
 *
 * IMPORTANT: must be created from the COOKIELESS Retrofit (`named("authNoCookieRetrofit")`).
 * Sending a cookie triggers Better Auth's origin-check middleware and the request is rejected with
 * 403 MISSING_OR_NULL_ORIGIN (the same bug that hit the iOS app).
 */
interface SocialAuthApiService {

    @POST("api/auth/sign-in/social")
    suspend fun signInSocial(
        @Body request: SocialSignInRequest
    ): Response<SocialSignInResponse>
}
