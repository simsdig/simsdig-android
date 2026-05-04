package com.android.data.source.remote.retrofit

import com.android.data.source.remote.dto.request.LetterActionRequest
import com.android.data.source.remote.dto.request.LetterRequest
import com.android.data.source.remote.dto.request.PresignedRequest
import com.android.data.source.remote.dto.response.LetterDetailResponse
import com.android.data.source.remote.dto.response.LetterResponse
import com.android.data.source.remote.dto.response.LettersResponse
import com.android.data.source.remote.dto.response.ListRecipientsResponse
import com.android.data.source.remote.dto.response.PresignedResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface LetterApiService {

    @POST("api/letters")
    suspend fun createLetter(
        @Body request: LetterRequest
    ): Response<LetterResponse>

    @GET("api/letters/{letterId}")
    suspend fun getLetterById(
        @Path("letterId") letterId: String
    ): Response<LetterDetailResponse>

    @GET("api/letters/me")
    suspend fun getUserLetters(): Response<LettersResponse>

    @POST("api/presigned")
    suspend fun createPresignedUrl(
        @Body request: PresignedRequest
    ): Response<PresignedResponse>

    @GET("api/letters/recipients")
    suspend fun getListRecipients(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1000,
        @Query("search") search: String? = null
    ): Response<ListRecipientsResponse>

    @POST("api/letters/{letterId}/actions")
    suspend fun updateLetter(
        @Path("letterId") letterId: String,
        @Body request: LetterActionRequest
    ): Response<LetterResponse>

}