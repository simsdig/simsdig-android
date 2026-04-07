package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.response.GetSettingsResponse
import retrofit2.http.GET

interface SettingsApiService {

    @GET("api/settings")
    suspend fun getSettings(): GetSettingsResponse
}
