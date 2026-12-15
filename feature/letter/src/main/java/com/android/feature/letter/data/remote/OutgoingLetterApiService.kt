package com.android.feature.letter.data.remote

import com.android.feature.letter.data.remote.dto.LetterEnvelope
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingLetterDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingRolesDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OutgoingLetterApiService {

    @GET("api/outgoing-letters/roles")
    suspend fun getRoles(): Response<LetterEnvelope<OutgoingRolesDto>>

    @GET("api/outgoing-letters")
    suspend fun getOutgoingLetters(
        @Query("view") view: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = LETTER_PAGE_LIMIT
    ): Response<LetterEnvelope<List<OutgoingLetterDto?>>>

    @GET("api/outgoing-letters/{outgoingLetterId}")
    suspend fun getOutgoingLetter(
        @Path("outgoingLetterId") outgoingLetterId: String
    ): Response<LetterEnvelope<OutgoingLetterDto>>
}
