package com.android.feature.letter.data.remote

import com.android.feature.letter.data.remote.dto.LetterActionRequest
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LetterRequest
import com.android.feature.letter.data.remote.dto.LetterRequestDecisionRequest
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LetterTypesResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.ListRecipientsResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

// Backend cap on `limit`; larger is a 400. The server default is 10, so send it explicitly.
private const val MAX_PAGE_LIMIT = 1000

internal const val LETTER_PAGE_LIMIT = 20

interface LetterApiService {

    @POST("api/letters")
    suspend fun createLetter(
        @Body request: LetterRequest
    ): Response<LetterResponse>

    // The types a request may be filed under, with each one's fields and required uploads (SG-491).
    @GET("api/letters/types")
    suspend fun getRequestTypes(): Response<LetterTypesResponse>

    @GET("api/letters/{letterId}")
    suspend fun getLetterById(
        @Path("letterId") letterId: String
    ): Response<LetterDetailResponse>

    @GET("api/letters/me")
    suspend fun getUserLetters(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT
    ): Response<LettersResponse>

    @GET("api/letters/recipients")
    suspend fun getListRecipients(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
        @Query("search") search: String? = null,
        // `DISPENSATION` lists students only (SG-221); any other value, or none, lists every user.
        @Query("letterType") letterType: String? = null
    ): Response<ListRecipientsResponse>

    @POST("api/letters/{letterId}/actions")
    suspend fun updateLetter(
        @Path("letterId") letterId: String,
        @Body request: LetterActionRequest
    ): Response<LetterResponse>

    @GET("api/letters/approvals")
    suspend fun getApprovals(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = LETTER_PAGE_LIMIT
    ): Response<LettersResponse>

    // Same endpoint as updateLetter, with the body an approver sends (APPROVE_REQUEST / REJECT_REQUEST).
    @POST("api/letters/{letterId}/actions")
    suspend fun decideRequest(
        @Path("letterId") letterId: String,
        @Body request: LetterRequestDecisionRequest
    ): Response<LetterResponse>

    // 204 No Content: `body()` is null on success, check `isSuccessful` instead.
    @DELETE("api/letters/{letterId}")
    suspend fun deleteLetter(
        @Path("letterId") letterId: String
    ): Response<Unit>

}
