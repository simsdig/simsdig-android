package com.android.core.common.settings.remote

import com.android.core.common.settings.remote.dto.GetSettingsResponse
import retrofit2.http.GET

interface SettingsApiService {

    @GET("api/settings")
    suspend fun getSettings(): GetSettingsResponse
}
