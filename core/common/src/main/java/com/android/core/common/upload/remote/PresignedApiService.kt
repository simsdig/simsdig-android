package com.android.core.common.upload.remote

import com.android.core.common.upload.remote.dto.PresignedRequest
import com.android.core.common.upload.remote.dto.PresignedResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Shared presigned-URL endpoint (`api/presigned`) used across features for direct-to-storage
 * uploads. Generic — not tied to any single feature.
 */
interface PresignedApiService {
    @POST("api/presigned")
    suspend fun createPresignedUrl(
        @Body request: PresignedRequest
    ): Response<PresignedResponse>
}
