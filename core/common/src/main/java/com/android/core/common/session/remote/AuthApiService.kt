package com.android.core.common.session.remote

import com.android.core.common.session.remote.dto.request.SignOutRequest
import com.android.core.common.session.remote.dto.response.SessionResponse
import com.android.core.common.session.remote.dto.response.SignOutResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApiService {

    @GET("api/auth/get-session")
    suspend fun getSession(): Response<SessionResponse>

    @POST("api/auth/sign-out")
    suspend fun signOut(
        @Body request: SignOutRequest
    ): Response<SignOutResponse>

}
