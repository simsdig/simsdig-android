package com.android.feature.letter.data.repository

import kotlin.coroutines.cancellation.CancellationException
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.letter.data.mapper.DispositionMapper
import com.android.feature.letter.data.mapper.OutgoingLetterMapper
import com.android.feature.letter.data.remote.OutgoingLetterApiService
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.repository.OutgoingLetterRepository
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

private const val VIEW_TASKS = "TASKS"
private const val VIEW_SHARED = "SHARED"

class OutgoingLetterRepositoryImpl(
    private val apiService: OutgoingLetterApiService,
) : OutgoingLetterRepository {

    override suspend fun getRoles(): Resource<OutgoingRoles> =
        execute({ apiService.getRoles() }) { OutgoingLetterMapper.toRoles(it.result) }

    override suspend fun getTasks(
        status: OutgoingLetterStatus,
        page: Int,
    ): Resource<DispositionPage<OutgoingLetterListItem>> = execute(
        call = { apiService.getOutgoingLetters(view = VIEW_TASKS, status = status.name, page = page) },
    ) { DispositionMapper.toPage(it, page, OutgoingLetterMapper::toNavigableListItem) }

    override suspend fun getSharedLetters(page: Int): Resource<DispositionPage<SharedDocument>> = execute(
        call = { apiService.getOutgoingLetters(view = VIEW_SHARED, page = page) },
    ) { DispositionMapper.toPage(it, page, OutgoingLetterMapper::toSharedDocument) }

    override suspend fun getOutgoingLetter(outgoingLetterId: String): Resource<OutgoingLetterDetail> =
        execute({ apiService.getOutgoingLetter(outgoingLetterId) }) { envelope ->
            envelope.result?.let(OutgoingLetterMapper::toDetail)
        }

    override suspend fun review(
        outgoingLetterId: String,
        action: ReviewAction,
    ): Resource<OutgoingLetterDetail?> = execute(
        call = { apiService.review(outgoingLetterId, OutgoingLetterMapper.toReviewRequest(action)) },
        acceptsEmptyResult = true,
    ) { envelope -> envelope.result?.let(OutgoingLetterMapper::toDetail) }

    override suspend fun decide(
        outgoingLetterId: String,
        action: DecisionAction,
    ): Resource<OutgoingLetterDetail?> = execute(
        call = { apiService.decide(outgoingLetterId, OutgoingLetterMapper.toDecisionRequest(action)) },
        acceptsEmptyResult = true,
    ) { envelope -> envelope.result?.let(OutgoingLetterMapper::toDetail) }

    /**
     * The one ladder every call walks: transport, HTTP status, body, `success`, then the mapper.
     * [map] returns null when the payload cannot be read, which is reported as a parse error, unless
     * [acceptsEmptyResult]: an action the server accepted stays a success without its detail, and the screen reloads.
     */
    private suspend fun <D, T> execute(
        call: suspend () -> Response<DispositionEnvelope<D>>,
        acceptsEmptyResult: Boolean = false,
        map: (DispositionEnvelope<D>) -> T?,
    ): Resource<T> {
        return try {
            val response = call()

            if (!response.isSuccessful) {
                return failure(response.code(), response.errorBody()?.string())
            }

            val body = response.body() ?: return Resource.Error(ErrorMessages.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ErrorMessages.UNEXPECTED_ERROR, isRefused = true)
            }

            val mapped = map(body)
            @Suppress("UNCHECKED_CAST")
            when {
                mapped != null -> Resource.Success(mapped)
                acceptsEmptyResult -> Resource.Success(null as T)
                else -> Resource.Error(ErrorMessages.PARSE_ERROR)
            }
        } catch (e: IOException) {
            Resource.Error(ErrorMessages.CONNECTION_ERROR, isOffline = true)
        } catch (e: HttpException) {
            Resource.Error(ErrorMessages.SERVER_ERROR)
        } catch (e: CancellationException) {
            // A cancelled scope must unwind, not surface as a failure the screen would show.
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    private fun <T> failure(httpCode: Int, raw: String?): Resource.Error<T> {
        val envelope = ApiErrorEnvelope.parse(raw)
        // The server's own text wins, as in LetterErrors; the table only fills in when it sent none.
        val fallback = OutgoingLetterMessages.forCode(envelope.code) ?: ErrorMessages.httpError(httpCode)
        return Resource.Error(
            message = envelope.displayMessage(fallback),
            isUnauthorized = httpCode == 401,
            fieldErrors = envelope.toFieldErrors(),
            isRefused = ApiErrorEnvelope.isRefusal(httpCode, raw),
            code = envelope.code,
        )
    }
}
