package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.response.CurrentUserResponse
import retrofit2.http.GET

interface UserApiService {

    @GET("api/users/me")
    suspend fun getCurrentUser(): CurrentUserResponse

}