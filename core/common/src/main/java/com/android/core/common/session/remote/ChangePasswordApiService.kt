package com.android.core.common.session.remote

import com.android.core.common.session.remote.dto.request.ChangePasswordRequest
import com.android.core.common.session.remote.dto.response.ChangePasswordResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Self-service change-password exchange (POST /api/auth/change-password).
 *
 * IMPORTANT: must be created from the COOKIE + ORIGIN Retrofit (`named("authCookieOriginRetrofit")`).
 * This is a Better Auth endpoint under `api/auth`; the user is authenticated by the **session cookie**
 * (the credential that authenticates every other request in the app — the Bearer token alone was
 * rejected with 401 UNAUTHORIZED on the previous cookieless client). That client keeps the cookie and
 * adds an `Origin` header (via `OriginHeaderInterceptor`) so Better Auth's origin-check does not reject
 * the cookie-bearing request with 403 MISSING_OR_NULL_ORIGIN.
 */
interface ChangePasswordApiService {

    @POST("api/auth/change-password")
    suspend fun changePassword(
        @Body request: ChangePasswordRequest
    ): Response<ChangePasswordResponse>
}
