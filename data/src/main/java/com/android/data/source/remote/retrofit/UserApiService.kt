package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.request.CurrentUserRequest
import com.android.data.source.remote.dto.response.GetCurrentUserResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH

interface UserApiService {

    @GET("api/users/me")
    suspend fun getCurrentUser(): GetCurrentUserResponse

    @PATCH("api/users/me")
    suspend fun updateCurrentUser(@Body request: CurrentUserRequest): GetCurrentUserResponse


}