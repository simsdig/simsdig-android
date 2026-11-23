package com.android.feature.letter.data.repository

import kotlin.coroutines.cancellation.CancellationException
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.letter.data.mapper.DispositionMapper
import com.android.feature.letter.data.remote.DispositionApiService
import com.android.feature.letter.data.remote.dto.disposition.DispositionCommentRequest
import com.android.feature.letter.data.remote.dto.disposition.DispositionEnvelope
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.model.disposition.RecipientOptions
import com.android.feature.letter.domain.repository.DispositionRepository
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class DispositionRepositoryImpl(
    private val apiService: DispositionApiService,
) : DispositionRepository {

    override suspend fun getRoles(): Resource<DispositionRoles> =
        execute({ apiService.getRoles() }) { DispositionMapper.toRoles(it.result) }

    override suspend fun getDispositions(
        view: DispositionListView,
        overdueOnly: Boolean,
        page: Int,
    ): Resource<DispositionPage<DispositionListItem>> = execute(
        call = {
            apiService.getDispositions(
                view = view.name,
                // The server reads `overdue=false` as a filter too, so the key is sent only when on.
                overdue = true.takeIf { overdueOnly },
                page = page,
            )
        },
    ) { DispositionMapper.toPage(it, page, DispositionMapper::toNavigableListItem) }

    override suspend fun getPendingLetters(page: Int): Resource<DispositionPage<IncomingLetter>> = execute(
        call = { apiService.getPendingLetters(page = page) },
    ) { DispositionMapper.toPage(it, page, DispositionMapper::toNavigableLetter) }

    override suspend fun getIncomingLetter(incomingLetterId: String): Resource<IncomingLetter> =
        execute({ apiService.getIncomingLetter(incomingLetterId) }) { envelope ->
            envelope.result?.let(DispositionMapper::toLetter)
        }

    override suspend fun getLetterDisposition(incomingLetterId: String): Resource<DispositionView> =
        execute({ apiService.getLetterDisposition(incomingLetterId) }) { envelope ->
            envelope.result?.let(DispositionMapper::toView)
        }

    override suspend fun getRecipientOptions(search: String?): Resource<RecipientOptions> =
        execute({ apiService.getRecipientOptions(search?.trim()?.takeIf { it.isNotEmpty() }) }) {
            DispositionMapper.toRecipientOptions(it.result)
        }

    override suspend fun disposeLetter(
        incomingLetterId: String,
        nature: Nature?,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
        deadline: String?,
    ): Resource<Disposition> = execute(
        call = {
            apiService.disposeLetter(
                incomingLetterId,
                DispositionMapper.toCreateRequest(nature, recipient, instruction, note, deadline),
            )
        },
    ) { envelope -> envelope.result?.let(DispositionMapper::toDisposition) }

    override suspend fun forwardDisposition(
        dispositionId: String,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
    ): Resource<Disposition> = execute(
        call = {
            apiService.forward(
                dispositionId,
                DispositionMapper.toForwardRequest(recipient, instruction, note),
            )
        },
    ) { envelope -> envelope.result?.let(DispositionMapper::toDisposition) }

    override suspend fun closeDisposition(
        dispositionId: String,
        close: CloseDisposition,
    ): Resource<Disposition> = execute(
        call = { apiService.close(dispositionId, DispositionMapper.toCloseRequest(close)) },
    ) { envelope -> envelope.result?.let(DispositionMapper::toDisposition) }

    override suspend fun commentDisposition(dispositionId: String, body: String): Resource<Disposition> =
        execute(
            call = { apiService.comment(dispositionId, DispositionCommentRequest(body = body.trim())) },
        ) { envelope -> envelope.result?.let(DispositionMapper::toDisposition) }

    /**
     * The one ladder every call walks: transport, HTTP status, body, `success`, then the mapper.
     * [map] returns null when the payload cannot be read, which is reported as a parse error.
     */
    private suspend fun <D, T> execute(
        call: suspend () -> Response<DispositionEnvelope<D>>,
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

            val mapped = map(body) ?: return Resource.Error(ErrorMessages.PARSE_ERROR)
            Resource.Success(mapped)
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
        val fallback = DispositionMessages.forCode(envelope.code)
            ?: if (httpCode == 413) DispositionMessages.UPLOAD_TOO_LARGE else ErrorMessages.httpError(httpCode)
        return Resource.Error(
            message = envelope.displayMessage(fallback),
            isUnauthorized = httpCode == 401,
            fieldErrors = envelope.toFieldErrors(),
            isRefused = ApiErrorEnvelope.isRefusal(httpCode, raw),
            code = envelope.code,
        )
    }
}
