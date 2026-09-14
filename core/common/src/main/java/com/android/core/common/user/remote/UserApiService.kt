package com.android.core.common.user.remote

import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.core.common.user.remote.dto.response.GetCurrentUserResponse
import com.android.core.common.user.remote.dto.response.GetSessionAccessResponse
import com.android.core.common.user.remote.dto.response.ProfileImageResponse
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part

interface UserApiService {

    @GET("api/users/me")
    suspend fun getCurrentUser(): GetCurrentUserResponse

    /** The caller's roles and permissions; no ability gate, so it answers for every account. */
    @GET("api/users/me/session")
    suspend fun getSessionAccess(): GetSessionAccessResponse

    @PATCH("api/users/me")
    suspend fun updateCurrentUser(@Body request: CurrentUserRequest): GetCurrentUserResponse

    @Multipart
    @POST("api/users/me/image")
    suspend fun uploadImage(
        @Part image: MultipartBody.Part
    ): ProfileImageResponse

}
