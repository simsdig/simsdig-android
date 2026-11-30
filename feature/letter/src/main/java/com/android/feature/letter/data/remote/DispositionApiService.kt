package com.android.feature.letter.data.remote

import com.android.feature.letter.data.remote.dto.disposition.DispositionCloseRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionCommentRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionCreateRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.data.remote.dto.disposition.DispositionForwardRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionRolesDto
import com.android.feature.letter.data.remote.dto.disposition.DispositionViewDto
import com.android.feature.letter.data.remote.dto.disposition.IncomingLetterDto
import com.android.feature.letter.data.remote.dto.disposition.RecipientOptionsDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

internal const val DISPOSITION_PAGE_LIMIT = 20

interface DispositionApiService {

    @GET("api/incoming-letters/{incomingLetterId}")
    suspend fun getIncomingLetter(
        @Path("incomingLetterId") incomingLetterId: String
    ): Response<DispositionEnvelope<IncomingLetterDto>>

    @GET("api/incoming-letters/{incomingLetterId}/disposition")
    suspend fun getLetterDisposition(
        @Path("incomingLetterId") incomingLetterId: String
    ): Response<DispositionEnvelope<DispositionViewDto>>

    @POST("api/incoming-letters/{incomingLetterId}/disposition")
    suspend fun disposeLetter(
        @Path("incomingLetterId") incomingLetterId: String,
        @Body request: DispositionCreateRequest
    ): Response<DispositionEnvelope<DispositionDto>>

    @GET("api/dispositions")
    suspend fun getDispositions(
        @Query("view") view: String,
        @Query("overdue") overdue: Boolean? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = DISPOSITION_PAGE_LIMIT
    ): Response<DispositionEnvelope<List<DispositionDto?>>>

    @GET("api/dispositions/pending-letters")
    suspend fun getPendingLetters(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = DISPOSITION_PAGE_LIMIT
    ): Response<DispositionEnvelope<List<IncomingLetterDto?>>>

    @GET("api/dispositions/roles")
    suspend fun getRoles(): Response<DispositionEnvelope<DispositionRolesDto>>

    @GET("api/dispositions/recipient-options")
    suspend fun getRecipientOptions(
        @Query("search") search: String? = null
    ): Response<DispositionEnvelope<RecipientOptionsDto>>

    @POST("api/dispositions/{dispositionId}/forward")
    suspend fun forward(
        @Path("dispositionId") dispositionId: String,
        @Body request: DispositionForwardRequest
    ): Response<DispositionEnvelope<DispositionDto>>

    @POST("api/dispositions/{dispositionId}/close")
    suspend fun close(
        @Path("dispositionId") dispositionId: String,
        @Body request: DispositionCloseRequest
    ): Response<DispositionEnvelope<DispositionDto>>

    @POST("api/dispositions/{dispositionId}/comments")
    suspend fun comment(
        @Path("dispositionId") dispositionId: String,
        @Body request: DispositionCommentRequest
    ): Response<DispositionEnvelope<DispositionDto>>
}
