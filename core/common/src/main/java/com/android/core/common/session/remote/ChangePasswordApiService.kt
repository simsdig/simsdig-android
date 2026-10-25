package com.android.core.common.session.remote

import com.android.core.common.session.remote.dto.request.ChangePasswordRequest
import com.android.core.common.session.remote.dto.response.ChangePasswordResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.PATCH

/**
 * `PATCH api/users/me/password` (SG-11): Core's own route, since Better Auth's change-password answers 401 to an OAuth token.
 * It ends every other session and keeps the calling one.
 */
interface ChangePasswordApiService {

    @PATCH("api/users/me/password")
    suspend fun changePassword(
        @Body request: ChangePasswordRequest
    ): Response<ChangePasswordResponse>
}
