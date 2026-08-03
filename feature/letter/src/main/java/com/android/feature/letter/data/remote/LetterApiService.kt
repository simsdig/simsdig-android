package com.android.feature.letter.data.remote

import com.android.feature.letter.data.remote.dto.LetterActionRequest
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LetterRequest
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.ListRecipientsResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Backend cap for `limit` on every paginated list route (`PaginationQuerySchema`); anything larger
 * is a 400. Sent explicitly wherever the whole list is needed, because the server default is `10`.
 */
private const val MAX_PAGE_LIMIT = 1000

interface LetterApiService {

    @POST("api/letters")
    suspend fun createLetter(
        @Body request: LetterRequest
    ): Response<LetterResponse>

    @GET("api/letters/{letterId}")
    suspend fun getLetterById(
        @Path("letterId") letterId: String
    ): Response<LetterDetailResponse>

    // The screen filters by status/type in memory, so it needs the full history in one page.
    @GET("api/letters/me")
    suspend fun getUserLetters(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT
    ): Response<LettersResponse>

    @GET("api/letters/recipients")
    suspend fun getListRecipients(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
        @Query("search") search: String? = null
    ): Response<ListRecipientsResponse>

    @POST("api/letters/{letterId}/actions")
    suspend fun updateLetter(
        @Path("letterId") letterId: String,
        @Body request: LetterActionRequest
    ): Response<LetterResponse>

    /**
     * Permanently deletes a letter along with the applicant's attachments and the reviewer's result
     * file (CR-583). Requires `manage:letter`.
     *
     * Answers `204 No Content`, so the type is [Unit]: Retrofit skips the converter entirely for a
     * 204/205, and reading `body()` here would be `null` on success — check `isSuccessful` instead.
     */
    @DELETE("api/letters/{letterId}")
    suspend fun deleteLetter(
        @Path("letterId") letterId: String
    ): Response<Unit>

}
