package com.android.feature.letter.data.remote

import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingDecisionRequest
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingLetterDto
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingReviewRequest
import com.android.feature.letter.data.remote.dto.outgoing.OutgoingRolesDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface OutgoingLetterApiService {

    @GET("api/outgoing-letters/roles")
    suspend fun getRoles(): Response<DispositionEnvelope<OutgoingRolesDto>>

    @GET("api/outgoing-letters")
    suspend fun getOutgoingLetters(
        @Query("view") view: String,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = DISPOSITION_PAGE_LIMIT
    ): Response<DispositionEnvelope<List<OutgoingLetterDto?>>>

    @GET("api/outgoing-letters/{outgoingLetterId}")
    suspend fun getOutgoingLetter(
        @Path("outgoingLetterId") outgoingLetterId: String
    ): Response<DispositionEnvelope<OutgoingLetterDto>>

    @POST("api/outgoing-letters/{outgoingLetterId}/review")
    suspend fun review(
        @Path("outgoingLetterId") outgoingLetterId: String,
        @Body request: OutgoingReviewRequest
    ): Response<DispositionEnvelope<OutgoingLetterDto>>

    @POST("api/outgoing-letters/{outgoingLetterId}/decision")
    suspend fun decide(
        @Path("outgoingLetterId") outgoingLetterId: String,
        @Body request: OutgoingDecisionRequest
    ): Response<DispositionEnvelope<OutgoingLetterDto>>
}
