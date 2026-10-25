package com.android.core.common.files.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Streaming

interface PrivateFileApiService {

    @Streaming
    @GET("api/files/{key}")
    suspend fun resolvePrivateFile(
        @Path("key", encoded = true) key: String
    ): Response<ResponseBody>
}
