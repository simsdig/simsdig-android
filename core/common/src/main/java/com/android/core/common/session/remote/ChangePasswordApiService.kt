package com.android.core.common.session.remote

import com.android.core.common.session.remote.dto.request.ChangePasswordRequest
import com.android.core.common.session.remote.dto.response.ChangePasswordResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.PATCH

/**
 * Changing your own password: `PATCH api/users/me/password`.
 *
 * Core's own route, not Better Auth's `POST api/auth/change-password` the app called until SG-4.
 * That endpoint resolves a session token and answers 401 to an OAuth access token by design, so an
 * app that signs in through the browser cannot reach it at all — SG-11 added this one for exactly
 * that reason and it accepts the bearer the rest of the app already sends.
 *
 * Built from the shared `named("retrofit")`, like every other authenticated call. The cookie +
 * Origin client the old endpoint needed is gone with the WebView session it carried.
 *
 * The route ends every other session the account holds and keeps the one making the request, so
 * there is nothing to send about other devices and no rotated token to store.
 */
interface ChangePasswordApiService {

    @PATCH("api/users/me/password")
    suspend fun changePassword(
        @Body request: ChangePasswordRequest
    ): Response<ChangePasswordResponse>
}
